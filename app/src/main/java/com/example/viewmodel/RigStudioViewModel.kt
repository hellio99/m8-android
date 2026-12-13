package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.RigDatabase
import com.example.data.RigRepository
import com.example.data.RigRoutingState
import com.example.midi.AndroidMidiHub
import com.example.model.ChordType
import com.example.model.FactoryPatches
import com.example.model.FmMacroTarget
import com.example.model.FmPatch
import com.example.model.M8Project
import com.example.model.M8Step
import com.example.model.MidiClockMode
import com.example.model.MidiDeviceSummary
import com.example.model.MidiHexEvent
import com.example.model.MidiNodeId
import com.example.model.OperatorState
import com.example.model.PadMode
import com.example.model.RigTab
import com.example.model.SmkControl
import com.example.model.SmkMappingPreset
import com.example.model.SmkPad
import com.example.synth.Dx7SysExCodec
import com.example.synth.Fm6OpAudioEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

class RigStudioViewModel(application: Application) : AndroidViewModel(application),
    AndroidMidiHub.IncomingMidiListener {

    private val repository = RigRepository(RigDatabase.getInstance(application).rigDao())
    private val audioEngine = Fm6OpAudioEngine()
    private val midiHub = AndroidMidiHub(application)

    val allPatches: StateFlow<List<FmPatch>> = repository.patches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FactoryPatches.patches)

    val routingState: StateFlow<RigRoutingState> = repository.routingState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RigRoutingState())

    val midiDevices: StateFlow<List<MidiDeviceSummary>> = midiHub.devices
    val hexEvents: StateFlow<List<MidiHexEvent>> = midiHub.hexEvents
    val isScanningBle: StateFlow<Boolean> = midiHub.isScanningBle
    val hardwareConnectedCount: StateFlow<Int> = midiHub.hardwareConnectedCount
    val scopeSamples: StateFlow<FloatArray> = audioEngine.scopeSamples
    val peakLevel: StateFlow<Float> = audioEngine.peakLevel

    private val _activeTab = MutableStateFlow(RigTab.FM1)
    val activeTab: StateFlow<RigTab> = _activeTab.asStateFlow()

    private val _activePatch = MutableStateFlow(FactoryPatches.patches.first())
    val activePatch: StateFlow<FmPatch> = _activePatch.asStateFlow()

    private val _m8Project = MutableStateFlow(M8Project())
    val m8Project: StateFlow<M8Project> = _m8Project.asStateFlow()

    private val _smkPreset = MutableStateFlow(SmkMappingPreset())
    val smkPreset: StateFlow<SmkMappingPreset> = _smkPreset.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentStep = MutableStateFlow(0)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _audioMuted = MutableStateFlow(false)
    val audioMuted: StateFlow<Boolean> = _audioMuted.asStateFlow()

    private val _activeNotes = MutableStateFlow<Set<Int>>(emptySet())
    val activeNotes: StateFlow<Set<Int>> = _activeNotes.asStateFlow()

    private val _chordMode = MutableStateFlow(ChordType.SINGLE)
    val chordMode: StateFlow<ChordType> = _chordMode.asStateFlow()

    private val _arpEnabled = MutableStateFlow(false)
    val arpEnabled: StateFlow<Boolean> = _arpEnabled.asStateFlow()

    private val _holdEnabled = MutableStateFlow(false)
    val holdEnabled: StateFlow<Boolean> = _holdEnabled.asStateFlow()

    private val _pitchBend = MutableStateFlow(0f)
    val pitchBend: StateFlow<Float> = _pitchBend.asStateFlow()

    private val _modWheel = MutableStateFlow(0.12f)
    val modWheel: StateFlow<Float> = _modWheel.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var sequencerJob: Job? = null
    private var arpJob: Job? = null
    private var heldNotes = mutableSetOf<Int>()
    private var arpIndex = 0
    private var lastArpNote: Int? = null

    init {
        audioEngine.setActivePatch(_activePatch.value)
        audioEngine.start()
        midiHub.start(this)

        viewModelScope.launch {
            repository.ensureSeeded()
            val savedPatches = repository.patches.first()
            if (savedPatches.isNotEmpty()) {
                _activePatch.value = savedPatches.first()
                audioEngine.setActivePatch(savedPatches.first())
            }
            val savedProjects = repository.m8Projects.first()
            if (savedProjects.isNotEmpty()) {
                _m8Project.value = savedProjects.first()
            }
            val savedSmk = repository.smkPresets.first()
            if (savedSmk.isNotEmpty()) {
                _smkPreset.value = savedSmk.first()
            }
        }
    }

    fun selectTab(tab: RigTab) {
        _activeTab.value = tab
    }

    fun onPauseAudio() {
        audioEngine.panicAllNotesOff()
    }

    // --- FM-1 Patch Editing & DX7 SysEx ---

    fun selectPatch(patch: FmPatch) {
        _activePatch.value = patch
        audioEngine.setActivePatch(patch)
        auditionQuickNote(60, 96, durationMs = 240L)
    }

    fun updatePatch(patch: FmPatch) {
        _activePatch.value = patch
        audioEngine.setActivePatch(patch)
    }

    fun savePatchAs(name: String) {
        viewModelScope.launch {
            val clean = name.trim().uppercase().take(10).ifBlank { "USER FM" }
            val toSave = _activePatch.value.copy(
                id = if (_activePatch.value.isFactory) 0L else _activePatch.value.id,
                name = clean,
                category = "USER",
                isFactory = false
            )
            val newId = repository.savePatch(toSave)
            _activePatch.value = toSave.copy(id = newId)
            emitToast("Saved FM-1 patch \"$clean\" locally")
        }
    }

    fun randomizePatch() {
        val algo = Random.nextInt(1, 33)
        val fb = Random.nextInt(0, 8)
        val ratios = listOf(0, 1, 1, 2, 2, 3, 4, 5, 7, 11, 14)
        val ops = (1..6).map { id ->
            OperatorState(
                id = id,
                enabled = true,
                coarseRatio = ratios.random(),
                fineRatio = if (Random.nextFloat() < 0.25f) Random.nextInt(0, 40) else 0,
                detune = Random.nextInt(5, 10),
                outputLevel = if (id == 1) Random.nextInt(88, 100) else Random.nextInt(45, 96),
                velocitySens = Random.nextInt(1, 5),
                r1 = Random.nextInt(72, 99),
                r2 = Random.nextInt(42, 85),
                r3 = Random.nextInt(25, 65),
                r4 = Random.nextInt(38, 76),
                l1 = 99,
                l2 = Random.nextInt(45, 88),
                l3 = Random.nextInt(0, 62),
                l4 = 0
            )
        }
        val next = _activePatch.value.copy(
            id = 0L,
            name = "RND FM ${Random.nextInt(10, 99)}",
            category = "RAND",
            algorithm = algo,
            feedback = fb,
            operators = ops,
            isFactory = false
        )
        updatePatch(next)
        auditionQuickNote(60, 104, 340L)
    }

    fun sendSysExToFm1() {
        val patch = _activePatch.value
        val ch = (routingState.value.fm1Channel - 1).coerceIn(0, 15)
        val syx = Dx7SysExCodec.encodeSingleVoice(patch, ch)
        midiHub.sendSysEx("FM-1 ED", "FM-1", syx, "DX7 VCED \"${patch.name.trim()}\"")
        emitToast("Sent 163B DX7 SysEx \"${patch.name.trim()}\" to M-VAVE FM-1")
    }

    fun importSysExFromUri(uri: Uri) {
        viewModelScope.launch {
            val imported = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        Dx7SysExCodec.decodeSysEx(stream.readBytes())
                    } ?: emptyList()
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            if (imported.isEmpty()) {
                emitToast("Could not parse .syx file (expecting DX7 1-voice or 32-voice bank)")
            } else {
                repository.savePatches(imported)
                val first = imported.first()
                _activePatch.value = first
                audioEngine.setActivePatch(first)
                val syx = Dx7SysExCodec.encodeSingleVoice(first)
                midiHub.sendSysEx("SYX IMP", "FM-1", syx, "Imported ${imported.size} DX7 voice(s)")
                emitToast("Imported ${imported.size} DX7 patch(es) into FM-1 library")
            }
        }
    }

    fun exportSysExToUri(uri: Uri) {
        viewModelScope.launch {
            val patch = _activePatch.value
            val syx = Dx7SysExCodec.encodeSingleVoice(patch, (routingState.value.fm1Channel - 1).coerceIn(0, 15))
            val ok = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(syx)
                        out.flush()
                    }
                    true
                } catch (_: Throwable) {
                    false
                }
            }
            emitToast(if (ok) "Exported ${patch.name.trim()}.syx (${syx.size} bytes)" else "Failed to write .syx file")
        }
    }

    // --- Transport & Dirtywave M8 Tracker Sequencer ---

    fun togglePlay() {
        if (_isPlaying.value) stopSequencer() else startSequencer()
    }

    fun setBpm(newBpm: Int) {
        val clamped = newBpm.coerceIn(40, 240)
        _m8Project.value = _m8Project.value.copy(bpm = clamped)
    }

    fun updateM8Project(updated: M8Project) {
        _m8Project.value = updated
    }

    fun saveM8Project() {
        viewModelScope.launch {
            repository.saveM8Project(_m8Project.value)
            emitToast("Saved M8 project \"${_m8Project.value.name}\" offline")
        }
    }

    fun auditionM8Step(trackIndex: Int, step: M8Step) {
        val note = step.note ?: return
        val patchList = allPatches.value
        val patch = patchList.getOrElse(step.instrument) { _activePatch.value }
        val trk = _m8Project.value.tracks.getOrNull(trackIndex)
        audioEngine.noteOn(note, step.velocity, patch)
        if (trk != null) {
            dispatchRoutedNoteOn(MidiNodeId.M8_SEQ, trk.midiChannel, note, step.velocity, triggerInternal = false)
        }
        viewModelScope.launch {
            delay(220L)
            audioEngine.noteOff(note)
            if (trk != null) dispatchRoutedNoteOff(MidiNodeId.M8_SEQ, trk.midiChannel, note, releaseInternal = false)
        }
    }

    private fun startSequencer() {
        sequencerJob?.cancel()
        _isPlaying.value = true
        _currentStep.value = 0
        if (routingState.value.clockMode == MidiClockMode.SEND_M8) {
            midiHub.sendClockRealtime(0xFA, "MIDI START (0xFA)")
        }
        sequencerJob = viewModelScope.launch {
            var step = 0
            while (isActive && _isPlaying.value) {
                _currentStep.value = step
                triggerSequencerStep(step)
                val proj = _m8Project.value
                val baseStepMs = (60_000.0 / proj.bpm.coerceIn(40, 240) / 4.0)
                val swingOffset = baseStepMs * (proj.swing / 100.0) * 0.33
                val stepMs = if (step % 2 == 0) baseStepMs + swingOffset else (baseStepMs - swingOffset).coerceAtLeast(35.0)
                delay(stepMs.toLong())
                step = (step + 1) % 16
            }
        }
    }

    private fun stopSequencer() {
        _isPlaying.value = false
        sequencerJob?.cancel()
        sequencerJob = null
        if (routingState.value.clockMode == MidiClockMode.SEND_M8) {
            midiHub.sendClockRealtime(0xFC, "MIDI STOP (0xFC)")
        }
        audioEngine.panicAllNotesOff()
    }

    private fun triggerSequencerStep(stepIdx: Int) {
        val proj = _m8Project.value
        val patchList = allPatches.value
        val hasSolo = proj.tracks.any { it.soloed }
        val routes = routingState.value.activeRoutes

        // 1. Apply M8 CC automation lanes for this step
        proj.ccLanes.forEach { lane ->
            val v = lane.stepValues.getOrElse(stepIdx) { 64 }
            applyFmMacro(lane.targetParam, v)
            if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.FM1_OUT.name}" in routes) {
                midiHub.sendCc("M8 ${lane.id}", "FM-1", lane.channel, lane.ccNumber, v)
            }
        }

        // 2. Trigger active tracks
        proj.tracks.forEach { trk ->
            val audible = !trk.muted && (!hasSolo || trk.soloed)
            if (!audible) return@forEach
            val st = trk.steps.getOrNull(stepIdx) ?: return@forEach
            val note = st.note ?: return@forEach
            val patch = patchList.getOrElse(st.instrument) { _activePatch.value }

            if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.INTERNAL_FM.name}" in routes) {
                audioEngine.noteOn(note, st.velocity, patch)
            }
            if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.FM1_OUT.name}" in routes) {
                midiHub.sendNoteOn("M8 T${trk.trackIndex + 1}", "FM-1", trk.midiChannel, note, st.velocity)
            }
            if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.M8_OUT.name}" in routes) {
                midiHub.sendNoteOn("M8 T${trk.trackIndex + 1}", "M8", trk.midiChannel, note, st.velocity)
            }

            // Gate release after 70% of step length
            val gateMs = ((60_000.0 / proj.bpm.coerceIn(40, 240) / 4.0) * 0.72).toLong().coerceAtLeast(45L)
            viewModelScope.launch {
                delay(gateMs)
                if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.INTERNAL_FM.name}" in routingState.value.activeRoutes) {
                    audioEngine.noteOff(note)
                }
                if ("${MidiNodeId.M8_SEQ.name}->${MidiNodeId.FM1_OUT.name}" in routingState.value.activeRoutes) {
                    midiHub.sendNoteOff("M8 T${trk.trackIndex + 1}", "FM-1", trk.midiChannel, note)
                }
            }
        }
    }

    // --- SMK-37 Controls & Pads ---

    fun onSmkControlChanged(isKnob: Boolean, controlId: String, newValue: Int) {
        val current = _smkPreset.value
        val updated = if (isKnob) {
            current.copy(knobs = current.knobs.map { if (it.id == controlId) it.copy(value = newValue) else it })
        } else {
            current.copy(faders = current.faders.map { if (it.id == controlId) it.copy(value = newValue) else it })
        }
        _smkPreset.value = updated
        val ctrl = (if (isKnob) updated.knobs else updated.faders).firstOrNull { it.id == controlId } ?: return
        applyFmMacro(ctrl.target, newValue)
        dispatchRoutedCc(MidiNodeId.SMK37_IN, ctrl.channel, ctrl.ccNumber, newValue)
    }

    fun updateSmkControlMapping(isKnob: Boolean, updatedCtrl: SmkControl) {
        val current = _smkPreset.value
        _smkPreset.value = if (isKnob) {
            current.copy(knobs = current.knobs.map { if (it.id == updatedCtrl.id) updatedCtrl else it })
        } else {
            current.copy(faders = current.faders.map { if (it.id == updatedCtrl.id) updatedCtrl else it })
        }
    }

    fun updateSmkPadMapping(updatedPad: SmkPad) {
        val current = _smkPreset.value
        _smkPreset.value = current.copy(
            pads = current.pads.map { if (it.index == updatedPad.index) updatedPad else it }
        )
    }

    fun onSmkPadPress(pad: SmkPad) {
        when (pad.mode) {
            PadMode.NOTE -> {
                dispatchRoutedNoteOn(MidiNodeId.SMK37_IN, pad.channel, pad.noteOrCc, 108, triggerInternal = true)
            }
            PadMode.CHORD -> {
                pad.chordType.intervals.forEach { iv ->
                    val n = (pad.noteOrCc + iv).coerceIn(24, 108)
                    dispatchRoutedNoteOn(MidiNodeId.SMK37_IN, pad.channel, n, 96, triggerInternal = true)
                }
            }
            PadMode.M8_MUTE -> {
                val trkIdx = pad.noteOrCc.coerceIn(0, 7)
                val proj = _m8Project.value
                val nextTracks = proj.tracks.mapIndexed { i, t ->
                    if (i == trkIdx) t.copy(muted = !t.muted) else t
                }
                _m8Project.value = proj.copy(tracks = nextTracks)
            }
            PadMode.CC_TOGGLE -> {
                val nextToggled = !pad.toggled
                updateSmkPadMapping(pad.copy(toggled = nextToggled))
                val v = if (nextToggled) 115 else 16
                dispatchRoutedCc(MidiNodeId.SMK37_IN, pad.channel, pad.noteOrCc, v)
                when (pad.noteOrCc) {
                    74 -> applyFmMacro(FmMacroTarget.MOD_INDEX, v)
                    71 -> applyFmMacro(FmMacroTarget.FEEDBACK, v)
                    1 -> applyFmMacro(FmMacroTarget.LFO_DEPTH, v)
                    64 -> toggleHold()
                }
            }
        }
    }

    fun onSmkPadRelease(pad: SmkPad) {
        when (pad.mode) {
            PadMode.NOTE -> dispatchRoutedNoteOff(MidiNodeId.SMK37_IN, pad.channel, pad.noteOrCc, releaseInternal = true)
            PadMode.CHORD -> {
                pad.chordType.intervals.forEach { iv ->
                    val n = (pad.noteOrCc + iv).coerceIn(24, 108)
                    dispatchRoutedNoteOff(MidiNodeId.SMK37_IN, pad.channel, n, releaseInternal = true)
                }
            }
            else -> Unit
        }
    }

    fun sendM8LearnPulse(channel: Int, ccNumber: Int, label: String) {
        midiHub.sendCc("M8 LEARN", "M8", channel, ccNumber, 64)
        midiHub.sendCc("M8 LEARN", "M8", channel, ccNumber, 96)
        emitToast("Sent M8 MIDI Learn pulse: CC$ccNumber CH$channel ($label)")
    }

    fun saveSmkPreset() {
        viewModelScope.launch {
            repository.saveSmkPreset(_smkPreset.value)
            emitToast("Saved SMK-37 mapping \"${_smkPreset.value.name}\" offline")
        }
    }

    // --- 37-Key Deck, Chord Mode, Arpeggiator & Ribbons ---

    fun setChordMode(mode: ChordType) {
        _chordMode.value = mode
    }

    fun toggleArp() {
        val next = !_arpEnabled.value
        _arpEnabled.value = next
        if (next) startArpeggiator() else stopArpeggiator()
    }

    fun toggleHold() {
        val next = !_holdEnabled.value
        _holdEnabled.value = next
        if (!next) {
            heldNotes.toList().forEach { releaseNoteInternal(it) }
            heldNotes.clear()
            _activeNotes.value = emptySet()
        }
    }

    fun setPitchBend(normalizedMinusOneToOne: Float) {
        _pitchBend.value = normalizedMinusOneToOne
        audioEngine.setPitchBend(normalizedMinusOneToOne)
        midiHub.sendPitchBend("37-KEY", "FM-1", routingState.value.fm1Channel, normalizedMinusOneToOne)
    }

    fun setModWheel(normalizedZeroToOne: Float) {
        _modWheel.value = normalizedZeroToOne
        audioEngine.setModWheel(normalizedZeroToOne)
        val ccVal = (normalizedZeroToOne * 127f).toInt().coerceIn(0, 127)
        dispatchRoutedCc(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, 1, ccVal)
    }

    fun onKeyDown(rootMidi: Int) {
        val notes = _chordMode.value.intervals.map { (rootMidi + it).coerceIn(24, 108) }
        if (_holdEnabled.value && rootMidi in heldNotes) {
            notes.forEach {
                heldNotes.remove(it)
                releaseNoteInternal(it)
            }
            _activeNotes.value = heldNotes.toSet()
            return
        }
        notes.forEach { n ->
            heldNotes.add(n)
            if (!_arpEnabled.value) {
                dispatchRoutedNoteOn(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, n, 104, triggerInternal = true)
            }
        }
        _activeNotes.value = heldNotes.toSet()
    }

    fun onKeyUp(rootMidi: Int) {
        if (_holdEnabled.value) return
        val notes = _chordMode.value.intervals.map { (rootMidi + it).coerceIn(24, 108) }
        notes.forEach { n ->
            heldNotes.remove(n)
            if (!_arpEnabled.value) {
                dispatchRoutedNoteOff(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, n, releaseInternal = true)
            }
        }
        _activeNotes.value = heldNotes.toSet()
    }

    fun onChordPadDown(rootMidi: Int, chord: ChordType) {
        val notes = chord.intervals.map { (rootMidi + it).coerceIn(24, 108) }
        notes.forEach { n ->
            heldNotes.add(n)
            if (!_arpEnabled.value) {
                dispatchRoutedNoteOn(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, n, 100, triggerInternal = true)
            }
        }
        _activeNotes.value = heldNotes.toSet()
    }

    fun onChordPadUp(rootMidi: Int, chord: ChordType) {
        if (_holdEnabled.value) return
        val notes = chord.intervals.map { (rootMidi + it).coerceIn(24, 108) }
        notes.forEach { n ->
            heldNotes.remove(n)
            if (!_arpEnabled.value) {
                dispatchRoutedNoteOff(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, n, releaseInternal = true)
            }
        }
        _activeNotes.value = heldNotes.toSet()
    }

    private fun startArpeggiator() {
        arpJob?.cancel()
        arpJob = viewModelScope.launch {
            while (isActive && _arpEnabled.value) {
                val sorted = heldNotes.sorted()
                lastArpNote?.let { prev ->
                    dispatchRoutedNoteOff(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, prev, releaseInternal = true)
                    lastArpNote = null
                }
                if (sorted.isNotEmpty()) {
                    val nextNote = sorted[arpIndex % sorted.size]
                    arpIndex++
                    dispatchRoutedNoteOn(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, nextNote, 102, triggerInternal = true)
                    lastArpNote = nextNote
                }
                val stepMs = (60_000.0 / _m8Project.value.bpm.coerceIn(40, 240) / 4.0).toLong().coerceAtLeast(45L)
                delay(stepMs)
            }
        }
    }

    private fun stopArpeggiator() {
        arpJob?.cancel()
        arpJob = null
        lastArpNote?.let {
            dispatchRoutedNoteOff(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, it, releaseInternal = true)
            lastArpNote = null
        }
    }

    // --- MIDI Hub & Patchbay ---

    fun hasBlePermissions(): Boolean = midiHub.hasBlePermissions()

    fun scanMidiDevices() {
        midiHub.scanUsbAndBle()
        emitToast("Scanning USB-C & BLE MIDI ports…")
    }

    fun toggleRoute(source: MidiNodeId, dest: MidiNodeId) {
        val current = routingState.value
        val key = "${source.name}->${dest.name}"
        val nextSet = if (key in current.activeRoutes) current.activeRoutes - key else current.activeRoutes + key
        viewModelScope.launch {
            repository.saveRouting(current.copy(activeRoutes = nextSet))
        }
    }

    fun setClockMode(mode: MidiClockMode) {
        viewModelScope.launch {
            repository.saveRouting(routingState.value.copy(clockMode = mode))
        }
    }

    fun updateMidiChannels(fm1Ch: Int, m8Ch: Int, smkCh: Int) {
        viewModelScope.launch {
            repository.saveRouting(
                routingState.value.copy(
                    fm1Channel = fm1Ch.coerceIn(1, 16),
                    m8ControlChannel = m8Ch.coerceIn(1, 16),
                    smkChannel = smkCh.coerceIn(1, 16)
                )
            )
        }
    }

    fun clearHexLog() = midiHub.clearLog()

    fun toggleAudioMute() {
        val next = !_audioMuted.value
        _audioMuted.value = next
        audioEngine.setMuted(next)
    }

    fun panicAllNotesOff() {
        stopSequencer()
        heldNotes.clear()
        _activeNotes.value = emptySet()
        audioEngine.panicAllNotesOff()
        midiHub.sendAllNotesOff()
        emitToast("PANIC: All internal & external MIDI notes silenced")
    }

    // --- Incoming Hardware MIDI Listener ---

    override fun onIncomingNoteOn(sourceGear: String, channel: Int, note: Int, velocity: Int) {
        val srcNode = if (sourceGear == "M8") MidiNodeId.M8_IN else MidiNodeId.SMK37_IN
        dispatchRoutedNoteOn(srcNode, channel, note, velocity, triggerInternal = true)
    }

    override fun onIncomingNoteOff(sourceGear: String, channel: Int, note: Int) {
        val srcNode = if (sourceGear == "M8") MidiNodeId.M8_IN else MidiNodeId.SMK37_IN
        dispatchRoutedNoteOff(srcNode, channel, note, releaseInternal = true)
    }

    override fun onIncomingCc(sourceGear: String, channel: Int, cc: Int, value: Int) {
        // Match incoming CC against SMK-37 mapped knobs/faders
        val preset = _smkPreset.value
        val matched = (preset.knobs + preset.faders).firstOrNull { it.ccNumber == cc }
        if (matched != null) {
            applyFmMacro(matched.target, value)
        }
        val srcNode = if (sourceGear == "M8") MidiNodeId.M8_IN else MidiNodeId.SMK37_IN
        dispatchRoutedCc(srcNode, channel, cc, value)
    }

    // --- Routing Helpers ---

    private fun dispatchRoutedNoteOn(
        source: MidiNodeId,
        channel: Int,
        note: Int,
        velocity: Int,
        triggerInternal: Boolean
    ) {
        val routes = routingState.value.activeRoutes
        if (triggerInternal && "${source.name}->${MidiNodeId.INTERNAL_FM.name}" in routes) {
            audioEngine.noteOn(note, velocity, _activePatch.value)
        }
        if ("${source.name}->${MidiNodeId.FM1_OUT.name}" in routes) {
            midiHub.sendNoteOn(source.label, "FM-1", channel, note, velocity)
        }
        if ("${source.name}->${MidiNodeId.M8_OUT.name}" in routes) {
            midiHub.sendNoteOn(source.label, "M8", channel, note, velocity)
        }
    }

    private fun dispatchRoutedNoteOff(
        source: MidiNodeId,
        channel: Int,
        note: Int,
        releaseInternal: Boolean
    ) {
        val routes = routingState.value.activeRoutes
        if (releaseInternal && "${source.name}->${MidiNodeId.INTERNAL_FM.name}" in routes) {
            audioEngine.noteOff(note)
        }
        if ("${source.name}->${MidiNodeId.FM1_OUT.name}" in routes) {
            midiHub.sendNoteOff(source.label, "FM-1", channel, note)
        }
        if ("${source.name}->${MidiNodeId.M8_OUT.name}" in routes) {
            midiHub.sendNoteOff(source.label, "M8", channel, note)
        }
    }

    private fun dispatchRoutedCc(source: MidiNodeId, channel: Int, cc: Int, value: Int) {
        val routes = routingState.value.activeRoutes
        if ("${source.name}->${MidiNodeId.FM1_OUT.name}" in routes) {
            midiHub.sendCc(source.label, "FM-1", channel, cc, value)
        }
        if ("${source.name}->${MidiNodeId.M8_OUT.name}" in routes) {
            midiHub.sendCc(source.label, "M8", channel, cc, value)
        }
    }

    private fun applyFmMacro(target: FmMacroTarget, midiValue0To127: Int) {
        val norm = (midiValue0To127.coerceIn(0, 127) / 127f)
        val dx99 = (norm * 99f).toInt().coerceIn(0, 99)
        when (target) {
            FmMacroTarget.MOD_INDEX -> audioEngine.setMacroModIndex(norm)
            FmMacroTarget.FEEDBACK -> {
                val fb = (norm * 7f).toInt().coerceIn(0, 7)
                updatePatch(_activePatch.value.copy(feedback = fb))
            }
            FmMacroTarget.OP1_LEVEL -> updateSingleOpLevel(1, dx99)
            FmMacroTarget.OP2_LEVEL -> updateSingleOpLevel(2, dx99)
            FmMacroTarget.OP3_LEVEL -> updateSingleOpLevel(3, dx99)
            FmMacroTarget.OP4_LEVEL -> updateSingleOpLevel(4, dx99)
            FmMacroTarget.OP5_LEVEL -> updateSingleOpLevel(5, dx99)
            FmMacroTarget.OP6_LEVEL -> updateSingleOpLevel(6, dx99)
            FmMacroTarget.ATTACK -> {
                val patch = _activePatch.value
                updatePatch(patch.copy(operators = patch.operators.map { it.copy(r1 = dx99) }))
            }
            FmMacroTarget.RELEASE -> audioEngine.setMacroReleaseScale(norm)
            FmMacroTarget.DETUNE_SPREAD -> audioEngine.setMacroDetuneSpread(norm)
            FmMacroTarget.LFO_DEPTH -> audioEngine.setModWheel(norm)
            FmMacroTarget.MASTER_VOL -> audioEngine.setMasterGain(norm)
            FmMacroTarget.EXTERNAL_CC -> Unit
        }
    }

    private fun updateSingleOpLevel(opId: Int, level: Int) {
        val patch = _activePatch.value
        updatePatch(patch.copy(operators = patch.operators.map {
            if (it.id == opId) it.copy(outputLevel = level) else it
        }))
    }

    private fun releaseNoteInternal(note: Int) {
        dispatchRoutedNoteOff(MidiNodeId.KEYS_TOUCH, routingState.value.fm1Channel, note, releaseInternal = true)
    }

    private fun auditionQuickNote(note: Int, velocity: Int, durationMs: Long) {
        audioEngine.noteOn(note, velocity, _activePatch.value)
        viewModelScope.launch {
            delay(durationMs)
            audioEngine.noteOff(note)
        }
    }

    private fun emitToast(msg: String) {
        _snackbarMessages.tryEmit(msg)
    }

    override fun onCleared() {
        super.onCleared()
        sequencerJob?.cancel()
        arpJob?.cancel()
        midiHub.stop()
        audioEngine.stop()
    }
}
