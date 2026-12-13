package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RigRoutingState
import com.example.model.MidiClockMode
import com.example.model.MidiDeviceSummary
import com.example.model.MidiEventType
import com.example.model.MidiHexEvent
import com.example.model.MidiNodeId
import com.example.ui.components.HardwarePanel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RigColors

@Composable
fun MidiHubScreen(
    devices: List<MidiDeviceSummary>,
    routingState: RigRoutingState,
    hexEvents: List<MidiHexEvent>,
    isScanningBle: Boolean,
    onScanMidi: () -> Unit,
    onToggleRoute: (source: MidiNodeId, dest: MidiNodeId) -> Unit,
    onChangeClockMode: (MidiClockMode) -> Unit,
    onUpdateChannels: (fm1Ch: Int, m8Ch: Int, smkCh: Int) -> Unit,
    onClearHexLog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf<MidiEventType?>(null) }

    val filteredEvents = remember(hexEvents, activeFilter) {
        if (activeFilter == null) hexEvents else hexEvents.filter { it.type == activeFilter }
    }

    val sources = remember { MidiNodeId.entries.filter { it.isSource } }
    val dests = remember { MidiNodeId.entries.filter { it.isDest } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Hardware USB-C & BLE MIDI Discovery Panel
        item {
            HardwarePanel(
                title = "USB-C & BLE MIDI INTERFACES",
                accentColor = RigColors.SmkEmerald,
                badge = if (isScanningBle) "SCANNING BLE…" else "${devices.size} PORTS",
                headerTrailing = {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 34.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(RigColors.SmkEmeraldGlow)
                            .border(1.dp, RigColors.SmkEmerald, RoundedCornerShape(7.dp))
                            .clickable { onScanMidi() }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("hub_scan_midi_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BluetoothSearching,
                            contentDescription = "Scan USB and BLE MIDI",
                            tint = RigColors.SmkEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("SCAN USB/BLE", style = MaterialTheme.typography.labelSmall, color = RigColors.SmkEmerald)
                    }
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    devices.forEach { dev ->
                        val gearAccent = when (dev.matchedGear) {
                            "FM-1" -> RigColors.FmCyan
                            "M8" -> RigColors.M8Amber
                            "SMK-37" -> RigColors.SmkEmerald
                            else -> RigColors.TextSecondary
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(RigColors.SurfaceWell)
                                .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (dev.transport == "BLE") Icons.Filled.BluetoothSearching else Icons.Filled.Usb,
                                    contentDescription = dev.transport,
                                    tint = gearAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = dev.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = RigColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${dev.transport} · ${if (dev.hasInput) "IN " else ""}${if (dev.hasOutput) "OUT" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RigColors.TextMuted
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(gearAccent.copy(alpha = 0.16f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(dev.matchedGear, style = MaterialTheme.typography.labelSmall, color = gearAccent)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (dev.connected) RigColors.SmkEmerald else RigColors.TextInactiveHex)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Signal Routing Patchbay Matrix
        item {
            HardwarePanel(
                title = "SIGNAL ROUTING PATCHBAY",
                accentColor = RigColors.FmCyan,
                badge = "LIVE MATRIX"
            ) {
                // Column Headers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SRC \\ DST",
                        style = MaterialTheme.typography.labelSmall,
                        color = RigColors.TextMuted,
                        modifier = Modifier.weight(1.2f)
                    )
                    dests.forEach { dst ->
                        val dstColor = when (dst) {
                            MidiNodeId.FM1_OUT -> RigColors.FmCyan
                            MidiNodeId.M8_OUT -> RigColors.M8Amber
                            else -> RigColors.SmkEmerald
                        }
                        Text(
                            text = dst.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = dstColor,
                            modifier = Modifier.weight(1f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                // Source Rows
                sources.forEach { src ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Column(modifier = Modifier.weight(1.2f)) {
                            Text(src.label, style = MaterialTheme.typography.labelMedium, color = RigColors.TextPrimary)
                            Text(src.role, style = MaterialTheme.typography.labelSmall, color = RigColors.TextMuted)
                        }
                        dests.forEach { dst ->
                            val key = "${src.name}->${dst.name}"
                            val active = key in routingState.activeRoutes
                            val accent = when (dst) {
                                MidiNodeId.FM1_OUT -> RigColors.FmCyan
                                MidiNodeId.M8_OUT -> RigColors.M8Amber
                                else -> RigColors.SmkEmerald
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (active) accent.copy(alpha = 0.2f) else RigColors.SurfaceWell)
                                    .border(
                                        1.dp,
                                        if (active) accent else RigColors.BorderHairline,
                                        RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onToggleRoute(src, dst) }
                                    .testTag("route_${src.name.lowercase()}_${dst.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (active) "● ON" else "—",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) accent else RigColors.TextInactiveHex
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Clock Sync Mode & MIDI Channels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    MidiClockMode.entries.forEach { mode ->
                        val sel = routingState.clockMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) RigColors.M8AmberGlow else RigColors.SurfaceWell)
                                .border(1.dp, if (sel) RigColors.M8Amber else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                                .clickable { onChangeClockMode(mode) }
                                .testTag("hub_clock_${mode.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(mode.label, style = MaterialTheme.typography.labelSmall, color = if (sel) RigColors.M8Amber else RigColors.TextSecondary)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChannelPill("FM-1 CH", routingState.fm1Channel, RigColors.FmCyan, Modifier.weight(1f)) { next ->
                        onUpdateChannels(next, routingState.m8ControlChannel, routingState.smkChannel)
                    }
                    ChannelPill("M8 MAP", routingState.m8ControlChannel, RigColors.M8Amber, Modifier.weight(1f)) { next ->
                        onUpdateChannels(routingState.fm1Channel, next, routingState.smkChannel)
                    }
                    ChannelPill("SMK-37", routingState.smkChannel, RigColors.SmkEmerald, Modifier.weight(1f)) { next ->
                        onUpdateChannels(routingState.fm1Channel, routingState.m8ControlChannel, next)
                    }
                }
            }
        }

        // 3. Real-Time Hex MIDI Event Monitor
        item {
            HardwarePanel(
                title = "REAL-TIME HEX MIDI MONITOR",
                accentColor = RigColors.M8Amber,
                badge = "${filteredEvents.size} PKT",
                headerTrailing = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(RigColors.SurfaceWell)
                            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { onClearHexLog() }
                            .testTag("hub_clear_log_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear hex MIDI log", tint = RigColors.TextSecondary, modifier = Modifier.size(16.dp))
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FilterChipBox("ALL", activeFilter == null, RigColors.TextPrimary, Modifier.weight(1f)) { activeFilter = null }
                    MidiEventType.entries.forEach { t ->
                        val col = when (t) {
                            MidiEventType.NOTE -> RigColors.M8Amber
                            MidiEventType.CC -> RigColors.SmkEmerald
                            MidiEventType.SYSEX -> RigColors.FmCyan
                            MidiEventType.CLOCK -> RigColors.TextSecondary
                        }
                        FilterChipBox(t.label, activeFilter == t, col, Modifier.weight(1f)) { activeFilter = t }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    color = RigColors.ObsidianBg,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, RigColors.BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    if (filteredEvents.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Play keys, twist SMK-37 knobs, or run M8 to inspect live hex MIDI frames.",
                                style = MaterialTheme.typography.bodySmall,
                                color = RigColors.TextMuted,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(filteredEvents, key = { it.id }) { ev ->
                                val col = when (ev.type) {
                                    MidiEventType.NOTE -> RigColors.M8Amber
                                    MidiEventType.CC -> RigColors.SmkEmerald
                                    MidiEventType.SYSEX -> RigColors.FmCyan
                                    MidiEventType.CLOCK -> RigColors.TextSecondary
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(RigColors.SurfaceCard)
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${ev.source}→${ev.dest}",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 9.sp,
                                        color = RigColors.TextMuted,
                                        modifier = Modifier.width(72.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.hexBytes,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = col,
                                        modifier = Modifier.width(86.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.summary,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        color = RigColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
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
private fun ChannelPill(
    label: String,
    channel: Int,
    accent: Color,
    modifier: Modifier,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(RigColors.SurfaceWell)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(7.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 40.dp)
                .clickable { onChange((channel - 1).coerceIn(1, 16)) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $label", tint = RigColors.TextSecondary, modifier = Modifier.size(14.dp))
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = RigColors.TextMuted)
            Text("CH$channel", style = MaterialTheme.typography.labelMedium, color = accent)
        }
        Box(
            modifier = Modifier
                .size(width = 26.dp, height = 40.dp)
                .clickable { onChange((channel + 1).coerceIn(1, 16)) },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $label", tint = RigColors.TextSecondary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun FilterChipBox(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.2f) else RigColors.SurfaceWell)
            .border(1.dp, if (selected) accent else RigColors.BorderHairline, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .testTag("hub_filter_${label.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) accent else RigColors.TextMuted)
    }
}
