package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Dx7Algorithms
import com.example.model.FmAlgorithmSpec
import com.example.model.FmPatch
import com.example.model.OperatorState
import com.example.synth.Dx7SysExCodec
import com.example.ui.components.HardwarePanel
import com.example.ui.components.RotaryKnob
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RigColors

@Composable
fun Fm1EditorScreen(
    activePatch: FmPatch,
    allPatches: List<FmPatch>,
    onSelectPatch: (FmPatch) -> Unit,
    onUpdatePatch: (FmPatch) -> Unit,
    onSavePatchAs: (String) -> Unit,
    onSendSysExToFm1: () -> Unit,
    onImportSyxClick: () -> Unit,
    onExportSyxClick: () -> Unit,
    onRandomizePatch: () -> Unit,
    onAuditionNoteOn: (Int) -> Unit,
    onAuditionNoteOff: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedOpId by remember { mutableIntStateOf(1) }
    var showAlgoGrid by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var draftName by remember(activePatch.id) { mutableStateOf(activePatch.name.trim()) }

    val algoSpec = remember(activePatch.algorithm) { Dx7Algorithms.get(activePatch.algorithm) }
    val selectedOp = activePatch.operators.firstOrNull { it.id == selectedOpId }
        ?: activePatch.operators.firstOrNull()
        ?: OperatorState(id = selectedOpId)

    val sysExPreview = remember(activePatch) {
        Dx7SysExCodec.formatHexPreview(Dx7SysExCodec.encodeSingleVoice(activePatch), 10)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Patch Bank & DX7 SysEx Toolbar
        item {
            HardwarePanel(
                title = "M-VAVE FM-1 · 6-OP ENGINE",
                accentColor = RigColors.FmCyan,
                badge = "DX7 SYX",
                headerTrailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactActionChip(
                            label = "RAND",
                            icon = Icons.Filled.Shuffle,
                            accent = RigColors.M8Amber,
                            tag = "fm1_randomize_button",
                            onClick = onRandomizePatch
                        )
                        CompactActionChip(
                            label = "SAVE",
                            icon = Icons.Filled.Save,
                            accent = RigColors.SmkEmerald,
                            tag = "fm1_save_button",
                            onClick = {
                                draftName = activePatch.name.trim()
                                showSaveDialog = true
                            }
                        )
                    }
                }
            ) {
                // Horizontal Patch Library Strip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(allPatches, key = { "${it.id}_${it.name}" }) { patch ->
                        val isSelected = patch.id == activePatch.id && patch.name == activePatch.name
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelectPatch(patch) }
                                .testTag("fm1_patch_${patch.id}"),
                            color = if (isSelected) RigColors.FmCyanGlow else RigColors.SurfaceWell,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) RigColors.FmCyan else RigColors.BorderHairline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = patch.name.trim().ifBlank { "VOICE" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) RigColors.FmCyan else RigColors.TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${patch.category} · ALG ${String.format("%02d", patch.algorithm)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RigColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // DX7 SysEx Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SysExBarButton(
                        label = "SEND FM-1",
                        icon = Icons.AutoMirrored.Filled.Send,
                        accent = RigColors.FmCyan,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("fm1_send_syx_button"),
                        onClick = onSendSysExToFm1
                    )
                    SysExBarButton(
                        label = "IMPORT .SYX",
                        icon = Icons.Filled.Upload,
                        accent = RigColors.M8Amber,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fm1_import_syx_button"),
                        onClick = onImportSyxClick
                    )
                    SysExBarButton(
                        label = "EXPORT .SYX",
                        icon = Icons.Filled.Download,
                        accent = RigColors.SmkEmerald,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("fm1_export_syx_button"),
                        onClick = onExportSyxClick
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SYX: $sysExPreview",
                    style = MaterialTheme.typography.labelSmall,
                    color = RigColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 2. 32-Algorithm Visualizer + Global Voice Controls
        item {
            HardwarePanel(
                title = "ALGORITHM ${String.format("%02d", activePatch.algorithm)} · ${algoSpec.name}",
                accentColor = RigColors.FmCyan,
                headerTrailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SmallIconStepButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            description = "Previous algorithm",
                            tag = "fm1_algo_prev",
                            onClick = {
                                val next = if (activePatch.algorithm <= 1) 32 else activePatch.algorithm - 1
                                onUpdatePatch(activePatch.copy(algorithm = next))
                            }
                        )
                        SmallIconStepButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            description = "Next algorithm",
                            tag = "fm1_algo_next",
                            onClick = {
                                val next = if (activePatch.algorithm >= 32) 1 else activePatch.algorithm + 1
                                onUpdatePatch(activePatch.copy(algorithm = next))
                            }
                        )
                        SmallIconStepButton(
                            icon = Icons.Filled.GridView,
                            description = "Show all 32 algorithms",
                            tag = "fm1_algo_grid_toggle",
                            highlighted = showAlgoGrid,
                            onClick = { showAlgoGrid = !showAlgoGrid }
                        )
                    }
                }
            ) {
                AlgorithmTopologyGraph(
                    spec = algoSpec,
                    operators = activePatch.operators,
                    selectedOpId = selectedOpId,
                    onSelectOp = { selectedOpId = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp)
                )

                AnimatedVisibility(visible = showAlgoGrid) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        for (row in 0 until 4) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0 until 8) {
                                    val num = row * 8 + col + 1
                                    val selected = num == activePatch.algorithm
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (selected) RigColors.FmCyan else RigColors.SurfaceWell)
                                            .border(
                                                1.dp,
                                                if (selected) RigColors.FmCyan else RigColors.BorderHairline,
                                                RoundedCornerShape(6.dp)
                                            )
                                            .clickable {
                                                onUpdatePatch(activePatch.copy(algorithm = num))
                                                showAlgoGrid = false
                                            }
                                            .testTag("fm1_algo_tile_$num"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = String.format("%02d", num),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) RigColors.ObsidianBg else RigColors.TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Global FM Voice Knobs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        label = "FEEDBK",
                        value = activePatch.feedback,
                        minValue = 0,
                        maxValue = 7,
                        accentColor = RigColors.SmkEmerald,
                        onValueChange = { onUpdatePatch(activePatch.copy(feedback = it)) },
                        valueText = "${activePatch.feedback}/7",
                        defaultValue = 4,
                        testTagName = "fm1_feedback_knob"
                    )
                    RotaryKnob(
                        label = "LFO SPD",
                        value = activePatch.lfoSpeed,
                        minValue = 0,
                        maxValue = 99,
                        accentColor = RigColors.FmCyan,
                        onValueChange = { onUpdatePatch(activePatch.copy(lfoSpeed = it)) },
                        defaultValue = 35,
                        testTagName = "fm1_lfo_speed_knob"
                    )
                    RotaryKnob(
                        label = "LFO DPT",
                        value = activePatch.lfoDepth,
                        minValue = 0,
                        maxValue = 99,
                        accentColor = RigColors.FmCyan,
                        onValueChange = { onUpdatePatch(activePatch.copy(lfoDepth = it)) },
                        defaultValue = 12,
                        testTagName = "fm1_lfo_depth_knob"
                    )
                    RotaryKnob(
                        label = "TRANSP",
                        value = activePatch.transpose,
                        minValue = 0,
                        maxValue = 48,
                        accentColor = RigColors.M8Amber,
                        onValueChange = { onUpdatePatch(activePatch.copy(transpose = it)) },
                        valueText = String.format("%+d", activePatch.transpose - 24),
                        defaultValue = 24,
                        testTagName = "fm1_transpose_knob"
                    )
                }
            }
        }

        // 3. 6-Operator Strip & Selected Operator Editor
        item {
            val isCarrier = selectedOp.id in algoSpec.carriers
            val opAccent = if (isCarrier) RigColors.FmCyan else RigColors.M8Amber

            HardwarePanel(
                title = "OPERATOR ${selectedOp.id} · ${if (isCarrier) "CARRIER" else "MODULATOR"}",
                accentColor = opAccent,
                badge = if (selectedOp.id == algoSpec.feedbackOp) "FB LOOP" else selectedOp.ratioLabel(),
                headerTrailing = {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 56.dp, minHeight = 32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selectedOp.enabled) RigColors.SmkEmeraldGlow else RigColors.SurfaceWell)
                            .border(
                                1.dp,
                                if (selectedOp.enabled) RigColors.SmkEmerald else RigColors.BorderHairline,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onUpdatePatch(updateOperator(activePatch, selectedOp.copy(enabled = !selectedOp.enabled)))
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("fm1_op_enable_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedOp.enabled) "ON" else "MUTED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selectedOp.enabled) RigColors.SmkEmerald else RigColors.TextMuted
                        )
                    }
                }
            ) {
                // 6 Operator Select Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    activePatch.operators.sortedBy { it.id }.forEach { op ->
                        val opIsCarrier = op.id in algoSpec.carriers
                        val sel = op.id == selectedOp.id
                        val accent = if (opIsCarrier) RigColors.FmCyan else RigColors.M8Amber
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) accent.copy(alpha = 0.18f) else RigColors.SurfaceWell)
                                .border(
                                    1.dp,
                                    if (sel) accent else RigColors.BorderHairline,
                                    RoundedCornerShape(7.dp)
                                )
                                .clickable { selectedOpId = op.id }
                                .padding(vertical = 5.dp, horizontal = 3.dp)
                                .testTag("fm1_op_tab_${op.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(if (op.enabled) accent else RigColors.TextInactiveHex)
                                )
                                Text(
                                    text = "OP${op.id}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sel) accent else RigColors.TextPrimary
                                )
                            }
                            Text(
                                text = if (opIsCarrier) "CAR" else "MOD",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "L${String.format("%02d", op.outputLevel)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RigColors.TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Operator Ratio / Output Knobs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob(
                        label = "COARSE",
                        value = selectedOp.coarseRatio,
                        minValue = 0,
                        maxValue = 31,
                        accentColor = opAccent,
                        valueText = if (selectedOp.coarseRatio == 0) "0.5" else "${selectedOp.coarseRatio}x",
                        onValueChange = { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(coarseRatio = it))) },
                        defaultValue = 1,
                        testTagName = "fm1_op_coarse_knob"
                    )
                    RotaryKnob(
                        label = "FINE",
                        value = selectedOp.fineRatio,
                        minValue = 0,
                        maxValue = 99,
                        accentColor = opAccent,
                        onValueChange = { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(fineRatio = it))) },
                        defaultValue = 0,
                        testTagName = "fm1_op_fine_knob"
                    )
                    RotaryKnob(
                        label = "DETUNE",
                        value = selectedOp.detune,
                        minValue = 0,
                        maxValue = 14,
                        accentColor = RigColors.SmkEmerald,
                        valueText = String.format("%+d", selectedOp.detune - 7),
                        onValueChange = { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(detune = it))) },
                        defaultValue = 7,
                        testTagName = "fm1_op_detune_knob"
                    )
                    RotaryKnob(
                        label = "LEVEL",
                        value = selectedOp.outputLevel,
                        minValue = 0,
                        maxValue = 99,
                        accentColor = opAccent,
                        onValueChange = { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(outputLevel = it))) },
                        defaultValue = 85,
                        testTagName = "fm1_op_level_knob"
                    )
                    RotaryKnob(
                        label = "VELO",
                        value = selectedOp.velocitySens,
                        minValue = 0,
                        maxValue = 7,
                        accentColor = RigColors.M8Amber,
                        onValueChange = { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(velocitySens = it))) },
                        defaultValue = 2,
                        testTagName = "fm1_op_vel_knob"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // DX7 4-Stage Envelope Visualizer
                EnvelopePreviewCanvas(
                    op = selectedOp,
                    accentColor = opAccent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Envelope Rates R1-R4
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob("R1 ATK", selectedOp.r1, 0, 99, opAccent, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(r1 = it))) }, knobSize = 46.dp, defaultValue = 95)
                    RotaryKnob("R2 D1", selectedOp.r2, 0, 99, opAccent, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(r2 = it))) }, knobSize = 46.dp, defaultValue = 70)
                    RotaryKnob("R3 D2", selectedOp.r3, 0, 99, opAccent, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(r3 = it))) }, knobSize = 46.dp, defaultValue = 50)
                    RotaryKnob("R4 REL", selectedOp.r4, 0, 99, opAccent, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(r4 = it))) }, knobSize = 46.dp, defaultValue = 60)
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Envelope Levels L1-L4
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    RotaryKnob("L1 PK", selectedOp.l1, 0, 99, RigColors.SmkEmerald, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(l1 = it))) }, knobSize = 46.dp, defaultValue = 99)
                    RotaryKnob("L2 BRK", selectedOp.l2, 0, 99, RigColors.SmkEmerald, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(l2 = it))) }, knobSize = 46.dp, defaultValue = 78)
                    RotaryKnob("L3 SUS", selectedOp.l3, 0, 99, RigColors.SmkEmerald, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(l3 = it))) }, knobSize = 46.dp, defaultValue = 45)
                    RotaryKnob("L4 END", selectedOp.l4, 0, 99, RigColors.SmkEmerald, { onUpdatePatch(updateOperator(activePatch, selectedOp.copy(l4 = it))) }, knobSize = 46.dp, defaultValue = 0)
                }
            }
        }

        // 4. Quick Audition Note Strip
        item {
            HardwarePanel(
                title = "QUICK AUDITION · C3–C4",
                accentColor = RigColors.SmkEmerald,
                badge = "HOLD TO PLAY"
            ) {
                val notes = listOf(48 to "C3", 50 to "D3", 52 to "E3", 53 to "F3", 55 to "G3", 57 to "A3", 59 to "B3", 60 to "C4")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    notes.forEach { (midi, label) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(RigColors.SurfaceWell)
                                .border(1.dp, RigColors.BorderBright, RoundedCornerShape(6.dp))
                                .pointerInput(midi) {
                                    detectTapGestures(
                                        onPress = {
                                            onAuditionNoteOn(midi)
                                            tryAwaitRelease()
                                            onAuditionNoteOff(midi)
                                        }
                                    )
                                }
                                .testTag("fm1_audition_key_$midi"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = RigColors.FmCyan
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = RigColors.SurfaceCard,
            titleContentColor = RigColors.TextPrimary,
            textContentColor = RigColors.TextSecondary,
            title = { Text("Save FM-1 Patch (DX7 Name)") },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 12) draftName = it.uppercase() },
                    label = { Text("Patch Name (max 10 DX7 chars)") },
                    singleLine = true,
                    modifier = Modifier.testTag("fm1_save_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSavePatchAs(draftName.ifBlank { "USER FM" })
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("fm1_save_confirm_button")
                ) {
                    Text("SAVE", color = RigColors.FmCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("CANCEL", color = RigColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AlgorithmTopologyGraph(
    spec: FmAlgorithmSpec,
    operators: List<OperatorState>,
    selectedOpId: Int,
    onSelectOp: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val opMap = operators.associateBy { it.id }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(RigColors.ObsidianBg)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp))
            .semantics { contentDescription = "Six-operator FM algorithm ${spec.number} routing diagram" }
            .pointerInput(spec.number) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    var closestOp = selectedOpId
                    var bestDist = Float.MAX_VALUE
                    spec.nodePositions.forEach { (opId, norm) ->
                        val cx = norm.first * w
                        val cy = norm.second * h
                        val d = (cx - offset.x) * (cx - offset.x) + (cy - offset.y) * (cy - offset.y)
                        if (d < bestDist) {
                            bestDist = d
                            closestOp = opId
                        }
                    }
                    onSelectOp(closestOp)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val nodeW = 38.dp.toPx()
            val nodeH = 26.dp.toPx()

            // Carrier output bus line at bottom
            val busY = h * 0.94f
            drawLine(
                color = RigColors.FmCyan.copy(alpha = 0.45f),
                start = Offset(w * 0.1f, busY),
                end = Offset(w * 0.9f, busY),
                strokeWidth = 1.5.dp.toPx()
            )

            // Draw modulation links (source -> target)
            for ((targetOp, sourceOps) in spec.modulations) {
                val tPos = spec.nodePositions[targetOp] ?: continue
                val tx = tPos.first * w
                val ty = tPos.second * h - nodeH / 2f
                for (srcOp in sourceOps) {
                    val sPos = spec.nodePositions[srcOp] ?: continue
                    val sx = sPos.first * w
                    val sy = sPos.second * h + nodeH / 2f
                    drawLine(
                        color = RigColors.M8Amber.copy(alpha = 0.7f),
                        start = Offset(sx, sy),
                        end = Offset(tx, ty),
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Draw carrier-to-bus stems
            for (cOp in spec.carriers) {
                val cPos = spec.nodePositions[cOp] ?: continue
                val cx = cPos.first * w
                val cy = cPos.second * h + nodeH / 2f
                drawLine(
                    color = RigColors.FmCyan,
                    start = Offset(cx, cy),
                    end = Offset(cx, busY),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Draw feedback loop arc on feedback operator
            spec.nodePositions[spec.feedbackOp]?.let { fbPos ->
                val fx = fbPos.first * w
                val fy = fbPos.second * h
                drawArc(
                    color = RigColors.SmkEmerald,
                    startAngle = -140f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(fx + nodeW * 0.25f, fy - nodeH * 0.85f),
                    size = Size(22.dp.toPx(), 22.dp.toPx()),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Draw operator nodes
            spec.nodePositions.forEach { (opId, norm) ->
                val cx = norm.first * w
                val cy = norm.second * h
                val isCarrier = opId in spec.carriers
                val isSelected = opId == selectedOpId
                val op = opMap[opId]
                val enabled = op?.enabled != false
                val accent = if (isCarrier) RigColors.FmCyan else RigColors.M8Amber
                val fill = when {
                    !enabled -> RigColors.ChassisPanel
                    isSelected -> accent.copy(alpha = 0.28f)
                    else -> RigColors.SurfaceWell
                }
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(cx - nodeW / 2f, cy - nodeH / 2f),
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                drawRoundRect(
                    color = if (isSelected) accent else accent.copy(alpha = if (enabled) 0.55f else 0.2f),
                    topLeft = Offset(cx - nodeW / 2f, cy - nodeH / 2f),
                    size = Size(nodeW, nodeH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = if (isSelected) 2.dp.toPx() else 1.dp.toPx())
                )
            }
        }

        // Overlay crisp mono labels for each operator box using BoxWithConstraints-free alignment
        spec.nodePositions.forEach { (opId, norm) ->
            val isCarrier = opId in spec.carriers
            val isSelected = opId == selectedOpId
            val accent = if (isCarrier) RigColors.FmCyan else RigColors.M8Amber
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopStart
            ) {
                androidx.compose.foundation.layout.BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val xDp = maxWidth * norm.first - 18.dp
                    val yDp = maxHeight * norm.second - 11.dp
                    Box(
                        modifier = Modifier
                            .padding(start = xDp.coerceAtLeast(0.dp), top = yDp.coerceAtLeast(0.dp))
                            .size(width = 36.dp, height = 22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "OP$opId",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EnvelopePreviewCanvas(
    op: OperatorState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(RigColors.ObsidianBg)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp))
    ) {
        val pad = 8.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2

        val t1 = ((100 - op.r1) / 100f).coerceIn(0.06f, 0.30f)
        val t2 = ((100 - op.r2) / 100f).coerceIn(0.10f, 0.28f)
        val t3 = ((100 - op.r3) / 100f).coerceIn(0.10f, 0.25f)
        val t4 = ((100 - op.r4) / 100f).coerceIn(0.10f, 0.30f)
        val total = t1 + t2 + t3 + t4

        val x0 = pad
        val x1 = x0 + w * (t1 / total)
        val x2 = x1 + w * (t2 / total)
        val x3 = x2 + w * (t3 / total)
        val x4 = pad + w

        fun yFor(level: Int): Float = pad + h * (1f - (level.coerceIn(0, 99) / 99f))
        val y0 = yFor(op.l4)
        val y1 = yFor(op.l1)
        val y2 = yFor(op.l2)
        val y3 = yFor(op.l3)
        val y4 = yFor(0)

        val linePath = Path().apply {
            moveTo(x0, y0)
            lineTo(x1, y1)
            lineTo(x2, y2)
            lineTo(x3, y3)
            lineTo(x4, y4)
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(x4, pad + h)
            lineTo(x0, pad + h)
            close()
        }
        drawPath(fillPath, color = accentColor.copy(alpha = 0.14f))
        drawPath(linePath, color = accentColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))

        listOf(Offset(x1, y1), Offset(x2, y2), Offset(x3, y3)).forEach { pt ->
            drawCircle(color = accentColor, radius = 3.2.dp.toPx(), center = pt)
        }
    }
}

@Composable
private fun CompactActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
    }
}

@Composable
private fun SysExBarButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(RigColors.SurfaceWell)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmallIconStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tag: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (highlighted) RigColors.FmCyanGlow else RigColors.SurfaceWell)
            .border(
                1.dp,
                if (highlighted) RigColors.FmCyan else RigColors.BorderHairline,
                RoundedCornerShape(6.dp)
            )
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (highlighted) RigColors.FmCyan else RigColors.TextSecondary,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun updateOperator(patch: FmPatch, updated: OperatorState): FmPatch {
    val nextOps = patch.operators.map { if (it.id == updated.id) updated else it }
    return patch.copy(operators = nextOps)
}
