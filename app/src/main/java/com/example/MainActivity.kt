package com.example

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.RigTab
import com.example.ui.components.TopConsoleBar
import com.example.ui.screens.Fm1EditorScreen
import com.example.ui.screens.KeysDeckScreen
import com.example.ui.screens.M8TrackerScreen
import com.example.ui.screens.MidiHubScreen
import com.example.ui.screens.Smk37MapperScreen
import com.example.ui.theme.Fm8RigTheme
import com.example.ui.theme.RigColors
import com.example.viewmodel.RigStudioViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: RigStudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            Fm8RigTheme {
                Fm8RigConsoleApp(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.onPauseAudio()
    }
}

@Composable
private fun Fm8RigConsoleApp(viewModel: RigStudioViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val activePatch by viewModel.activePatch.collectAsStateWithLifecycle()
    val allPatches by viewModel.allPatches.collectAsStateWithLifecycle()
    val m8Project by viewModel.m8Project.collectAsStateWithLifecycle()
    val smkPreset by viewModel.smkPreset.collectAsStateWithLifecycle()
    val routingState by viewModel.routingState.collectAsStateWithLifecycle()
    val midiDevices by viewModel.midiDevices.collectAsStateWithLifecycle()
    val hexEvents by viewModel.hexEvents.collectAsStateWithLifecycle()
    val isScanningBle by viewModel.isScanningBle.collectAsStateWithLifecycle()
    val hardwareCount by viewModel.hardwareConnectedCount.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val currentStep by viewModel.currentStep.collectAsStateWithLifecycle()
    val audioMuted by viewModel.audioMuted.collectAsStateWithLifecycle()
    val activeNotes by viewModel.activeNotes.collectAsStateWithLifecycle()
    val chordMode by viewModel.chordMode.collectAsStateWithLifecycle()
    val arpEnabled by viewModel.arpEnabled.collectAsStateWithLifecycle()
    val holdEnabled by viewModel.holdEnabled.collectAsStateWithLifecycle()
    val pitchBend by viewModel.pitchBend.collectAsStateWithLifecycle()
    val modWheel by viewModel.modWheel.collectAsStateWithLifecycle()
    val scopeSamples by viewModel.scopeSamples.collectAsStateWithLifecycle()
    val peakLevel by viewModel.peakLevel.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back press returns to FM-1 home workspace when on secondary workspaces
    BackHandler(enabled = activeTab != RigTab.FM1) {
        viewModel.selectTab(RigTab.FM1)
    }

    // Zero-permission Storage Access Framework pickers for DX7 .syx files
    val importSyxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importSysExFromUri(uri)
    }

    val exportSyxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) viewModel.exportSysExToUri(uri)
    }

    // Runtime BLE MIDI permissions (Android 12+ S and above)
    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.scanMidiDevices()
    }

    fun triggerMidiScan() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !viewModel.hasBlePermissions()) {
            blePermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            )
        } else {
            viewModel.scanMidiDevices()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg)
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = RigColors.ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = RigColors.SurfaceCard,
                        contentColor = RigColors.FmCyan
                    )
                }
            },
            topBar = {
                TopConsoleBar(
                    patchName = activePatch.name,
                    bpm = m8Project.bpm,
                    isPlaying = isPlaying,
                    audioMuted = audioMuted,
                    hardwareCount = hardwareCount,
                    scopeSamples = scopeSamples,
                    peakLevel = peakLevel,
                    onTogglePlay = { viewModel.togglePlay() },
                    onChangeBpm = { viewModel.setBpm(it) },
                    onToggleMute = { viewModel.toggleAudioMute() },
                    onPanic = { viewModel.panicAllNotesOff() }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = RigColors.ChassisPanel,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        RigTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val tabAccent = accentForTab(tab)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = iconForTab(tab),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tabAccent,
                                    selectedTextColor = tabAccent,
                                    indicatorColor = tabAccent.copy(alpha = 0.16f),
                                    unselectedIconColor = RigColors.TextMuted,
                                    unselectedTextColor = RigColors.TextMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .let { if (useRail) it.windowInsetsPadding(WindowInsets.navigationBars) else it }
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = RigColors.ChassisPanel,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        RigTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            val tabAccent = accentForTab(tab)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = iconForTab(tab),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = tabAccent,
                                    selectedTextColor = tabAccent,
                                    indicatorColor = tabAccent.copy(alpha = 0.16f),
                                    unselectedIconColor = RigColors.TextMuted,
                                    unselectedTextColor = RigColors.TextMuted
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        RigTab.FM1 -> Fm1EditorScreen(
                            activePatch = activePatch,
                            allPatches = allPatches,
                            onSelectPatch = { viewModel.selectPatch(it) },
                            onUpdatePatch = { viewModel.updatePatch(it) },
                            onSavePatchAs = { viewModel.savePatchAs(it) },
                            onSendSysExToFm1 = { viewModel.sendSysExToFm1() },
                            onImportSyxClick = { importSyxLauncher.launch(arrayOf("*/*")) },
                            onExportSyxClick = {
                                val fileName = "${activePatch.name.trim().replace(" ", "_")}.syx"
                                exportSyxLauncher.launch(fileName)
                            },
                            onRandomizePatch = { viewModel.randomizePatch() },
                            onAuditionNoteOn = { viewModel.onKeyDown(it) },
                            onAuditionNoteOff = { viewModel.onKeyUp(it) }
                        )

                        RigTab.M8 -> M8TrackerScreen(
                            project = m8Project,
                            patches = allPatches,
                            currentStep = currentStep,
                            isPlaying = isPlaying,
                            onUpdateProject = { viewModel.updateM8Project(it) },
                            onSaveProject = { viewModel.saveM8Project() },
                            onAuditionStep = { trackIdx, step -> viewModel.auditionM8Step(trackIdx, step) }
                        )

                        RigTab.SMK37 -> Smk37MapperScreen(
                            preset = smkPreset,
                            mutedTrackIndices = m8Project.tracks.filter { it.muted }.map { it.trackIndex }.toSet(),
                            onControlChanged = { isKnob, id, v -> viewModel.onSmkControlChanged(isKnob, id, v) },
                            onUpdateControlMapping = { isKnob, ctrl -> viewModel.updateSmkControlMapping(isKnob, ctrl) },
                            onUpdatePadMapping = { pad -> viewModel.updateSmkPadMapping(pad) },
                            onPadPress = { pad -> viewModel.onSmkPadPress(pad) },
                            onPadRelease = { pad -> viewModel.onSmkPadRelease(pad) },
                            onSendM8LearnPulse = { ch, cc, lbl -> viewModel.sendM8LearnPulse(ch, cc, lbl) },
                            onSavePreset = { viewModel.saveSmkPreset() }
                        )

                        RigTab.KEYS -> KeysDeckScreen(
                            activePatch = activePatch,
                            allPatches = allPatches,
                            activeNotes = activeNotes,
                            chordMode = chordMode,
                            arpEnabled = arpEnabled,
                            holdEnabled = holdEnabled,
                            pitchBend = pitchBend,
                            modWheel = modWheel,
                            onSelectPatch = { viewModel.selectPatch(it) },
                            onSetChordMode = { viewModel.setChordMode(it) },
                            onToggleArp = { viewModel.toggleArp() },
                            onToggleHold = { viewModel.toggleHold() },
                            onPitchBendChange = { viewModel.setPitchBend(it) },
                            onModWheelChange = { viewModel.setModWheel(it) },
                            onKeyDown = { viewModel.onKeyDown(it) },
                            onKeyUp = { viewModel.onKeyUp(it) },
                            onChordPadDown = { root, chord -> viewModel.onChordPadDown(root, chord) },
                            onChordPadUp = { root, chord -> viewModel.onChordPadUp(root, chord) }
                        )

                        RigTab.HUB -> MidiHubScreen(
                            devices = midiDevices,
                            routingState = routingState,
                            hexEvents = hexEvents,
                            isScanningBle = isScanningBle,
                            onScanMidi = { triggerMidiScan() },
                            onToggleRoute = { src, dst -> viewModel.toggleRoute(src, dst) },
                            onChangeClockMode = { viewModel.setClockMode(it) },
                            onUpdateChannels = { fm1, m8, smk -> viewModel.updateMidiChannels(fm1, m8, smk) },
                            onClearHexLog = { viewModel.clearHexLog() }
                        )
                    }
                }
            }
        }
    }
}

private fun iconForTab(tab: RigTab): ImageVector = when (tab) {
    RigTab.FM1 -> Icons.Filled.GraphicEq
    RigTab.M8 -> Icons.Filled.GridOn
    RigTab.SMK37 -> Icons.Filled.Tune
    RigTab.KEYS -> Icons.Filled.Piano
    RigTab.HUB -> Icons.Filled.Cable
}

private fun accentForTab(tab: RigTab) = when (tab) {
    RigTab.FM1 -> RigColors.FmCyan
    RigTab.M8 -> RigColors.M8Amber
    RigTab.SMK37 -> RigColors.SmkEmerald
    RigTab.KEYS -> RigColors.FmCyan
    RigTab.HUB -> RigColors.SmkEmerald
}
