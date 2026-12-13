package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FmPatch
import com.example.model.M8CcLane
import com.example.model.M8Project
import com.example.model.M8Step
import com.example.model.MidiNoteFormatter
import com.example.ui.components.HardwarePanel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RigColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class M8SubView(val label: String) {
    PHRASE("PHRASE"),
    CHAIN("SONG / CHAIN"),
    CC_LANES("CC LANES")
}

private val FX_COMMANDS = listOf("---", "CCA", "CCB", "CCC", "CCD", "CCE", "CCF", "ARP", "VIB")

@Composable
fun M8TrackerScreen(
    project: M8Project,
    patches: List<FmPatch>,
    currentStep: Int,
    isPlaying: Boolean,
    onUpdateProject: (M8Project) -> Unit,
    onSaveProject: () -> Unit,
    onAuditionStep: (trackIndex: Int, step: M8Step) -> Unit,
    modifier: Modifier = Modifier
) {
    var subView by remember { mutableStateOf(M8SubView.PHRASE) }
    var selectedTrackIdx by remember { mutableIntStateOf(1) }
    var selectedStepIdx by remember { mutableIntStateOf(0) }
    var selectedLaneIdx by remember { mutableIntStateOf(0) }

    val activeTrack = project.tracks.getOrElse(selectedTrackIdx) { project.tracks.first() }
    val activeStep = activeTrack.steps.getOrElse(selectedStepIdx) { M8Step(selectedStepIdx) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. M8 Sub-View Bar + Swing + Save
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            M8SubView.entries.forEach { view ->
                val selected = subView == view
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) RigColors.M8AmberGlow else RigColors.SurfaceCard)
                        .border(
                            1.dp,
                            if (selected) RigColors.M8Amber else RigColors.BorderHairline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { subView = view }
                        .testTag("m8_subview_${view.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = view.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) RigColors.M8Amber else RigColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }

            // Save project pill
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(RigColors.SurfaceCard)
                    .border(1.dp, RigColors.SmkEmerald.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .clickable { onSaveProject() }
                    .testTag("m8_save_project_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = "Save M8 tracker project",
                    tint = RigColors.SmkEmerald,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 2. 8-Track Strip (T1..T8) with Mute/Solo
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            itemsIndexed(project.tracks) { idx, track ->
                val selected = idx == selectedTrackIdx
                val hasSolo = project.tracks.any { it.soloed }
                val audible = !track.muted && (!hasSolo || track.soloed)
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 84.dp, minHeight = 52.dp)
                        .clickable { selectedTrackIdx = idx }
                        .testTag("m8_track_tab_${idx + 1}"),
                    color = if (selected) RigColors.M8AmberGlow else RigColors.SurfaceCard,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (selected) RigColors.M8Amber else RigColors.BorderHairline
                    )
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "T${idx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) RigColors.M8Amber else RigColors.FmCyan
                            )
                            Text(
                                text = "CH${track.midiChannel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RigColors.TextMuted
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (track.muted) RigColors.DangerRedGlow else RigColors.SurfaceWell)
                                    .clickable {
                                        val updatedTracks = project.tracks.mapIndexed { i, t ->
                                            if (i == idx) t.copy(muted = !t.muted) else t
                                        }
                                        onUpdateProject(project.copy(tracks = updatedTracks))
                                    }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                    .testTag("m8_mute_t${idx + 1}")
                            ) {
                                Text(
                                    text = "M",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (track.muted) RigColors.DangerRed else RigColors.TextMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (track.soloed) RigColors.SmkEmeraldGlow else RigColors.SurfaceWell)
                                    .clickable {
                                        val updatedTracks = project.tracks.mapIndexed { i, t ->
                                            if (i == idx) t.copy(soloed = !t.soloed) else t
                                        }
                                        onUpdateProject(project.copy(tracks = updatedTracks))
                                    }
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                                    .testTag("m8_solo_t${idx + 1}")
                            ) {
                                Text(
                                    text = "S",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (track.soloed) RigColors.SmkEmerald else RigColors.TextMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (audible) RigColors.TextPrimary else RigColors.TextInactiveHex,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Main Workspace Content based on M8 SubView
        when (subView) {
            M8SubView.PHRASE -> {
                // Authentic M8 Hex Grid
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    color = RigColors.ChassisPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RigColors.BorderHairline)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Column headers
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(RigColors.SurfaceWell)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HexHeaderCell("STP", 0.6f, RigColors.TextMuted)
                            HexHeaderCell("NOTE", 1.1f, RigColors.M8Amber)
                            HexHeaderCell("VEL", 0.8f, RigColors.SmkEmerald)
                            HexHeaderCell("INS", 0.8f, RigColors.FmCyan)
                            HexHeaderCell("FX", 0.9f, RigColors.M8Amber)
                            HexHeaderCell("VAL", 0.8f, RigColors.TextSecondary)
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 2.dp)
                        ) {
                            itemsIndexed(activeTrack.steps) { rowIdx, step ->
                                val isCursor = rowIdx == selectedStepIdx
                                val isPlayhead = isPlaying && rowIdx == currentStep
                                val isBeatLine = rowIdx % 4 == 0
                                val rowBg = when {
                                    isPlayhead -> RigColors.M8Amber.copy(alpha = 0.22f)
                                    isCursor -> RigColors.FmCyan.copy(alpha = 0.16f)
                                    isBeatLine -> RigColors.SurfaceCard
                                    else -> Color.Transparent
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp)
                                        .background(rowBg)
                                        .clickable { selectedStepIdx = rowIdx }
                                        .padding(horizontal = 10.dp)
                                        .testTag("m8_step_row_$rowIdx"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = MidiNoteFormatter.hex2(rowIdx),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = if (isPlayhead || isBeatLine) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isPlayhead) RigColors.M8Amber else RigColors.TextMuted,
                                        modifier = Modifier.weight(0.6f)
                                    )
                                    Text(
                                        text = MidiNoteFormatter.format(step.note),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 13.sp,
                                        fontWeight = if (step.note != null) FontWeight.Bold else FontWeight.Normal,
                                        color = if (step.note != null) RigColors.M8Amber else RigColors.TextInactiveHex,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Text(
                                        text = if (step.note != null) MidiNoteFormatter.hex2(step.velocity) else "--",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = if (step.note != null) RigColors.SmkEmerald else RigColors.TextInactiveHex,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    Text(
                                        text = if (step.note != null) "P${MidiNoteFormatter.hex2(step.instrument + 1)}" else "--",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = if (step.note != null) RigColors.FmCyan else RigColors.TextInactiveHex,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    Text(
                                        text = step.fxCommand,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = if (step.fxCommand != "---") RigColors.M8Amber else RigColors.TextInactiveHex,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    Text(
                                        text = if (step.fxCommand != "---") MidiNoteFormatter.hex2(step.fxValue) else "--",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 12.sp,
                                        color = if (step.fxCommand != "---") RigColors.TextPrimary else RigColors.TextInactiveHex,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Tactile M8 Hex Entry Pad
                Surface(
                    color = RigColors.SurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RigColors.BorderHairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HexStepperControl(
                                label = "NOTE",
                                value = MidiNoteFormatter.format(activeStep.note),
                                accent = RigColors.M8Amber,
                                onMinus = {
                                    val base = activeStep.note ?: 60
                                    val updated = activeStep.copy(note = (base - 1).coerceIn(24, 96))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                    onAuditionStep(selectedTrackIdx, updated)
                                },
                                onPlus = {
                                    val base = activeStep.note ?: 59
                                    val updated = activeStep.copy(note = (base + 1).coerceIn(24, 96))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                    onAuditionStep(selectedTrackIdx, updated)
                                },
                                modifier = Modifier.weight(1.25f)
                            )
                            HexStepperControl(
                                label = "OCT",
                                value = if (activeStep.note != null) "${(activeStep.note / 12) - 1}" else "-",
                                accent = RigColors.FmCyan,
                                onMinus = {
                                    val base = activeStep.note ?: 60
                                    val updated = activeStep.copy(note = (base - 12).coerceIn(24, 96))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                },
                                onPlus = {
                                    val base = activeStep.note ?: 48
                                    val updated = activeStep.copy(note = (base + 12).coerceIn(24, 96))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            // Clear step button
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RigColors.DangerRedGlow)
                                    .border(1.dp, RigColors.DangerRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val cleared = activeStep.copy(note = null, fxCommand = "---", fxValue = 0)
                                        onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, cleared))
                                    }
                                    .testTag("m8_clear_step_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Backspace, contentDescription = "Clear step", tint = RigColors.DangerRed, modifier = Modifier.size(18.dp))
                            }
                            // Audition step button
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RigColors.SmkEmeraldGlow)
                                    .border(1.dp, RigColors.SmkEmerald.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val toPlay = if (activeStep.note == null) activeStep.copy(note = 60) else activeStep
                                        if (activeStep.note == null) {
                                            onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, toPlay))
                                        }
                                        onAuditionStep(selectedTrackIdx, toPlay)
                                    }
                                    .testTag("m8_audition_step_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Audition step", tint = RigColors.SmkEmerald, modifier = Modifier.size(20.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HexStepperControl(
                                label = "VEL",
                                value = MidiNoteFormatter.hex2(activeStep.velocity),
                                accent = RigColors.SmkEmerald,
                                onMinus = {
                                    val updated = activeStep.copy(velocity = (activeStep.velocity - 8).coerceIn(1, 127))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                },
                                onPlus = {
                                    val updated = activeStep.copy(velocity = (activeStep.velocity + 8).coerceIn(1, 127))
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, updated))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexStepperControl(
                                label = "PATCH",
                                value = "P${MidiNoteFormatter.hex2(activeStep.instrument + 1)}",
                                accent = RigColors.FmCyan,
                                onMinus = {
                                    val maxIdx = (patches.size - 1).coerceAtLeast(0)
                                    val next = if (activeStep.instrument <= 0) maxIdx else activeStep.instrument - 1
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, activeStep.copy(instrument = next)))
                                },
                                onPlus = {
                                    val maxIdx = (patches.size - 1).coerceAtLeast(0)
                                    val next = if (activeStep.instrument >= maxIdx) 0 else activeStep.instrument + 1
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, activeStep.copy(instrument = next)))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HexStepperControl(
                                label = "FX",
                                value = activeStep.fxCommand,
                                accent = RigColors.M8Amber,
                                onMinus = {
                                    val cur = FX_COMMANDS.indexOf(activeStep.fxCommand).coerceAtLeast(0)
                                    val next = FX_COMMANDS[(cur - 1 + FX_COMMANDS.size) % FX_COMMANDS.size]
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, activeStep.copy(fxCommand = next)))
                                },
                                onPlus = {
                                    val cur = FX_COMMANDS.indexOf(activeStep.fxCommand).coerceAtLeast(0)
                                    val next = FX_COMMANDS[(cur + 1) % FX_COMMANDS.size]
                                    onUpdateProject(updateTrackStep(project, selectedTrackIdx, selectedStepIdx, activeStep.copy(fxCommand = next, fxValue = if (activeStep.fxValue == 0) 0x50 else activeStep.fxValue)))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            M8SubView.CHAIN -> {
                HardwarePanel(
                    title = "SONG / CHAIN MATRIX · 8 TRACKS",
                    accentColor = RigColors.M8Amber,
                    badge = "SWING ${project.swing}%",
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SWING", style = MaterialTheme.typography.labelMedium, color = RigColors.TextSecondary)
                        listOf(0, 12, 25, 38, 50).forEach { sw ->
                            val active = project.swing == sw
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) RigColors.M8AmberGlow else RigColors.SurfaceWell)
                                    .border(1.dp, if (active) RigColors.M8Amber else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                                    .clickable { onUpdateProject(project.copy(swing = sw)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("$sw%", style = MaterialTheme.typography.labelSmall, color = if (active) RigColors.M8Amber else RigColors.TextPrimary)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4-Bar x 8-Track Chain Table
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(4) { barIdx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "B${MidiNoteFormatter.hex2(barIdx)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RigColors.M8Amber,
                                    modifier = Modifier.width(28.dp)
                                )
                                project.tracks.forEachIndexed { tIdx, trk ->
                                    val phraseVal = trk.chainPhrases.getOrElse(barIdx) { 0 }
                                    val isPopulated = trk.steps.any { it.note != null } && phraseVal >= 0
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isPopulated) RigColors.FmCyanGlow else RigColors.SurfaceWell)
                                            .border(
                                                1.dp,
                                                if (tIdx == selectedTrackIdx) RigColors.M8Amber else RigColors.BorderHairline,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                val nextPhrase = when (phraseVal) {
                                                    -1 -> 0
                                                    0 -> 1
                                                    1 -> 2
                                                    else -> -1
                                                }
                                                val updatedTracks = project.tracks.mapIndexed { ti, t ->
                                                    if (ti == tIdx) {
                                                        val nextChain = t.chainPhrases.toMutableList()
                                                        while (nextChain.size <= barIdx) nextChain.add(0)
                                                        nextChain[barIdx] = nextPhrase
                                                        t.copy(chainPhrases = nextChain)
                                                    } else t
                                                }
                                                onUpdateProject(project.copy(tracks = updatedTracks))
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (phraseVal < 0) "--" else MidiNoteFormatter.hex2(phraseVal),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (phraseVal < 0) RigColors.TextInactiveHex else RigColors.FmCyan
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Tip: Tap any chain cell to cycle Phrase 00 / 01 / 02 / Off (--). Track MIDI channels CH2–CH9 transmit live to Dirtywave M8 or FM-1.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RigColors.TextSecondary
                    )
                }
            }

            M8SubView.CC_LANES -> {
                val lane = project.ccLanes.getOrElse(selectedLaneIdx) { project.ccLanes.first() }
                HardwarePanel(
                    title = "M8 CC AUTOMATION · ${lane.id} (${lane.label})",
                    accentColor = RigColors.FmCyan,
                    badge = "CC${lane.ccNumber} · CH${lane.channel}",
                    modifier = Modifier.weight(1f)
                ) {
                    // Lane selector pills
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(project.ccLanes) { idx, l ->
                            val sel = idx == selectedLaneIdx
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 36.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (sel) RigColors.FmCyanGlow else RigColors.SurfaceWell)
                                    .border(1.dp, if (sel) RigColors.FmCyan else RigColors.BorderHairline, RoundedCornerShape(7.dp))
                                    .clickable { selectedLaneIdx = idx }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("m8_cc_lane_${l.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${l.id} · ${l.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) RigColors.FmCyan else RigColors.TextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Drawable 16-Step CC Automation Bar Graph
                    CcLaneBarEditor(
                        lane = lane,
                        playheadStep = if (isPlaying) currentStep else -1,
                        onUpdateStepValue = { stepIdx, value ->
                            val updatedLanes = project.ccLanes.mapIndexed { i, l ->
                                if (i == selectedLaneIdx) {
                                    val nextVals = l.stepValues.toMutableList()
                                    if (stepIdx in nextVals.indices) nextVals[stepIdx] = value.coerceIn(0, 127)
                                    l.copy(stepValues = nextVals)
                                } else l
                            }
                            onUpdateProject(project.copy(ccLanes = updatedLanes))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Curve generators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CurveButton("RAMP", Modifier.weight(1f)) {
                            val vals = List(16) { (it * 8).coerceIn(0, 127) }
                            onUpdateProject(updateCcLaneValues(project, selectedLaneIdx, vals))
                        }
                        CurveButton("TRI", Modifier.weight(1f)) {
                            val vals = List(16) { 120 - abs(it - 8) * 14 }
                            onUpdateProject(updateCcLaneValues(project, selectedLaneIdx, vals))
                        }
                        CurveButton("RAND", Modifier.weight(1f)) {
                            val vals = List(16) { Random.nextInt(16, 122) }
                            onUpdateProject(updateCcLaneValues(project, selectedLaneIdx, vals))
                        }
                        CurveButton("FLAT", Modifier.weight(1f)) {
                            val vals = List(16) { 64 }
                            onUpdateProject(updateCcLaneValues(project, selectedLaneIdx, vals))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CcLaneBarEditor(
    lane: M8CcLane,
    playheadStep: Int,
    onUpdateStepValue: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(RigColors.ObsidianBg)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp))
            .pointerInput(lane.id) {
                detectTapGestures { offset ->
                    val step = ((offset.x / size.width) * 16f).toInt().coerceIn(0, 15)
                    val valInt = ((1f - (offset.y / size.height)) * 127f).roundToInt().coerceIn(0, 127)
                    onUpdateStepValue(step, valInt)
                }
            }
            .pointerInput(lane.id) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val pos = change.position
                    val step = ((pos.x / size.width) * 16f).toInt().coerceIn(0, 15)
                    val valInt = ((1f - (pos.y / size.height)) * 127f).roundToInt().coerceIn(0, 127)
                    onUpdateStepValue(step, valInt)
                }
            }
            .testTag("m8_cc_lane_canvas")
    ) {
        val barSlotW = size.width / 16f
        val padX = 2.dp.toPx()
        val padY = 8.dp.toPx()
        val usableH = size.height - padY * 2

        // Horizontal guide lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = padY + usableH * frac
            drawLine(
                color = RigColors.BorderHairline.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        lane.stepValues.forEachIndexed { idx, value ->
            val frac = (value.coerceIn(0, 127) / 127f)
            val barH = usableH * frac
            val left = idx * barSlotW + padX
            val barW = (barSlotW - padX * 2).coerceAtLeast(4f)
            val isPlay = idx == playheadStep
            val barColor = if (isPlay) RigColors.M8Amber else if (idx % 4 == 0) RigColors.FmCyan else RigColors.FmCyanDim

            drawRoundRect(
                color = barColor.copy(alpha = if (isPlay) 0.95f else 0.75f),
                topLeft = Offset(left, padY + usableH - barH),
                size = Size(barW, barH.coerceAtLeast(3.dp.toPx())),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
private fun CurveButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(RigColors.SurfaceWell)
            .border(1.dp, RigColors.BorderBright, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .testTag("m8_cc_curve_${label.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RigColors.FmCyan)
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.HexHeaderCell(text: String, weight: Float, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = Modifier.weight(weight)
    )
}

@Composable
private fun HexStepperControl(
    label: String,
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
                .size(width = 34.dp, height = 42.dp)
                .clickable { onMinus() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $label", tint = RigColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = RigColors.TextMuted)
            Text(value, style = MaterialTheme.typography.labelMedium, color = accent, textAlign = TextAlign.Center, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 42.dp)
                .clickable { onPlus() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $label", tint = RigColors.TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

private fun updateTrackStep(project: M8Project, trackIdx: Int, stepIdx: Int, updated: M8Step): M8Project {
    val nextTracks = project.tracks.mapIndexed { ti, trk ->
        if (ti == trackIdx) {
            trk.copy(steps = trk.steps.mapIndexed { si, st -> if (si == stepIdx) updated else st })
        } else trk
    }
    return project.copy(tracks = nextTracks)
}

private fun updateCcLaneValues(project: M8Project, laneIdx: Int, values: List<Int>): M8Project {
    val nextLanes = project.ccLanes.mapIndexed { i, l ->
        if (i == laneIdx) l.copy(stepValues = values) else l
    }
    return project.copy(ccLanes = nextLanes)
}
