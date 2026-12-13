package com.example.model

/**
 * Primary workspaces in FM8 Rig Console.
 */
enum class RigTab(val label: String, val tag: String) {
    FM1("FM-1", "nav_tab_fm1"),
    M8("M8", "nav_tab_m8"),
    SMK37("SMK-37", "nav_tab_smk37"),
    KEYS("KEYS", "nav_tab_keys"),
    HUB("HUB", "nav_tab_hub")
}

/**
 * Single Dirtywave M8-style tracker step row (00..0F).
 */
data class M8Step(
    val stepIndex: Int,           // 0..15
    val note: Int? = null,        // MIDI note 0..127, null = "---"
    val velocity: Int = 0x64,     // 0x00..0x7F
    val instrument: Int = 0,      // Patch index 0..7
    val fxCommand: String = "---",// e.g., "CCA", "CCB", "ARP", "VIB", "DEL", "---"
    val fxValue: Int = 0x00       // 0x00..0x7F
)

/**
 * One of 8 tracks in the Dirtywave M8 tracker matrix.
 */
data class M8Track(
    val trackIndex: Int,          // 0..7 (T1..T8)
    val name: String,
    val patchId: Long,
    val midiChannel: Int,         // 1..16
    val muted: Boolean = false,
    val soloed: Boolean = false,
    val chainPhrases: List<Int> = listOf(0, 0, 1, 0), // 4-bar chain phrase indices
    val steps: List<M8Step> = List(16) { M8Step(it) }
)

/**
 * Dirtywave M8-style MIDI CC Automation Lane (CCA..CCH).
 */
data class M8CcLane(
    val id: String,               // "CCA".."CCH"
    val label: String,            // e.g. "MOD IDX", "FEEDBK", "BRIGHT"
    val ccNumber: Int,            // 0..127
    val channel: Int = 1,         // 1..16
    val targetParam: FmMacroTarget = FmMacroTarget.MOD_INDEX,
    val stepValues: List<Int> = List(16) { 64 } // 0..127 per step
)

/**
 * Full Dirtywave M8-style tracker project persisted locally in Room.
 */
data class M8Project(
    val id: Long = 1L,
    val name: String = "NEON GLASS 01",
    val bpm: Int = 124,
    val swing: Int = 12,          // 0..75 %
    val tracks: List<M8Track> = defaultTracks(),
    val ccLanes: List<M8CcLane> = defaultCcLanes()
) {
    companion object {
        fun defaultTracks(): List<M8Track> = listOf(
            M8Track(
                trackIndex = 0, name = "FM KICK", patchId = 6, midiChannel = 2,
                steps = List(16) { i ->
                    when (i) {
                        0, 4, 8, 12 -> M8Step(i, note = 36, velocity = 0x7A, instrument = 5, fxCommand = "CCA", fxValue = 0x58)
                        14 -> M8Step(i, note = 36, velocity = 0x54, instrument = 5)
                        else -> M8Step(i, instrument = 5)
                    }
                }
            ),
            M8Track(
                trackIndex = 1, name = "SOLID BS", patchId = 2, midiChannel = 3,
                steps = List(16) { i ->
                    when (i) {
                        0 -> M8Step(i, note = 36, velocity = 0x70, instrument = 1, fxCommand = "CCB", fxValue = 0x48)
                        3 -> M8Step(i, note = 36, velocity = 0x62, instrument = 1)
                        6 -> M8Step(i, note = 39, velocity = 0x6C, instrument = 1)
                        8 -> M8Step(i, note = 43, velocity = 0x72, instrument = 1, fxCommand = "CCB", fxValue = 0x68)
                        10 -> M8Step(i, note = 41, velocity = 0x64, instrument = 1)
                        12 -> M8Step(i, note = 34, velocity = 0x70, instrument = 1)
                        14 -> M8Step(i, note = 39, velocity = 0x66, instrument = 1)
                        else -> M8Step(i, instrument = 1)
                    }
                }
            ),
            M8Track(
                trackIndex = 2, name = "EP CHORD", patchId = 1, midiChannel = 4,
                steps = List(16) { i ->
                    when (i) {
                        0 -> M8Step(i, note = 60, velocity = 0x5C, instrument = 0, fxCommand = "CCC", fxValue = 0x50)
                        4 -> M8Step(i, note = 63, velocity = 0x54, instrument = 0)
                        8 -> M8Step(i, note = 67, velocity = 0x60, instrument = 0)
                        12 -> M8Step(i, note = 62, velocity = 0x58, instrument = 0)
                        else -> M8Step(i, instrument = 0)
                    }
                }
            ),
            M8Track(
                trackIndex = 3, name = "CRYSTAL", patchId = 7, midiChannel = 5,
                steps = List(16) { i ->
                    when (i) {
                        2 -> M8Step(i, note = 72, velocity = 0x5A, instrument = 6)
                        5 -> M8Step(i, note = 75, velocity = 0x52, instrument = 6)
                        7 -> M8Step(i, note = 79, velocity = 0x62, instrument = 6, fxCommand = "CCD", fxValue = 0x64)
                        11 -> M8Step(i, note = 74, velocity = 0x58, instrument = 6)
                        15 -> M8Step(i, note = 70, velocity = 0x50, instrument = 6)
                        else -> M8Step(i, instrument = 6)
                    }
                }
            ),
            M8Track(
                trackIndex = 4, name = "FM BELL", patchId = 3, midiChannel = 6,
                steps = List(16) { i ->
                    when (i) {
                        0 -> M8Step(i, note = 72, velocity = 0x4E, instrument = 2)
                        12 -> M8Step(i, note = 79, velocity = 0x48, instrument = 2)
                        else -> M8Step(i, instrument = 2)
                    }
                }
            ),
            M8Track(trackIndex = 5, name = "BRASS", patchId = 4, midiChannel = 7),
            M8Track(trackIndex = 6, name = "GLASS PD", patchId = 5, midiChannel = 8),
            M8Track(trackIndex = 7, name = "ACID LD", patchId = 8, midiChannel = 9)
        )

        fun defaultCcLanes(): List<M8CcLane> = listOf(
            M8CcLane("CCA", "MOD IDX", 74, 1, FmMacroTarget.MOD_INDEX, listOf(42, 48, 56, 68, 84, 72, 60, 52, 48, 64, 88, 96, 110, 92, 74, 54)),
            M8CcLane("CCB", "FEEDBACK", 71, 1, FmMacroTarget.FEEDBACK, listOf(28, 34, 40, 48, 56, 62, 70, 78, 86, 74, 66, 54, 48, 42, 36, 32)),
            M8CcLane("CCC", "OP2 LVL", 73, 1, FmMacroTarget.OP2_LEVEL, listOf(64, 60, 58, 72, 88, 80, 68, 60, 72, 82, 92, 84, 70, 62, 58, 64)),
            M8CcLane("CCD", "DETUNE", 75, 1, FmMacroTarget.DETUNE_SPREAD, listOf(24, 24, 36, 48, 60, 48, 36, 24, 28, 42, 56, 72, 60, 48, 34, 24)),
            M8CcLane("CCE", "RELEASE", 72, 1, FmMacroTarget.RELEASE, listOf(58, 58, 58, 64, 72, 68, 60, 58, 54, 54, 62, 74, 80, 72, 64, 58)),
            M8CcLane("CCF", "LFO DPTH", 1, 1, FmMacroTarget.LFO_DEPTH, listOf(12, 16, 20, 28, 36, 44, 52, 48, 40, 32, 24, 20, 16, 14, 12, 12))
        )
    }
}

/**
 * Internal FM-1 DSP parameters that SMK-37 knobs/faders and M8 CC lanes can modulate live.
 */
enum class FmMacroTarget(val shortLabel: String) {
    MOD_INDEX("MOD IDX"),
    FEEDBACK("FEEDBK"),
    OP1_LEVEL("OP1 LVL"),
    OP2_LEVEL("OP2 LVL"),
    OP3_LEVEL("OP3 LVL"),
    OP4_LEVEL("OP4 LVL"),
    OP5_LEVEL("OP5 LVL"),
    OP6_LEVEL("OP6 LVL"),
    ATTACK("ATTACK"),
    RELEASE("RELEASE"),
    DETUNE_SPREAD("DETUNE"),
    LFO_DEPTH("LFO AMT"),
    MASTER_VOL("MASTER"),
    EXTERNAL_CC("EXT CC")
}

enum class ControlAccent { CYAN, AMBER, EMERALD }

/**
 * Assignable SMK-37 Rotary Knob (K1..K8) or Fader (F1..F8 across Bank A/B).
 */
data class SmkControl(
    val id: String,               // "K1".."K8", "F1".."F8"
    val label: String,
    val ccNumber: Int,            // 0..127
    val channel: Int = 1,         // 1..16
    val value: Int = 64,          // 0..127
    val minVal: Int = 0,
    val maxVal: Int = 127,
    val target: FmMacroTarget = FmMacroTarget.MOD_INDEX,
    val accent: ControlAccent = ControlAccent.EMERALD
)

enum class PadMode(val label: String) {
    NOTE("NOTE"),
    CHORD("CHORD"),
    CC_TOGGLE("CC TGL"),
    M8_MUTE("M8 MUTE")
}

/**
 * Assignable SMK-37 RGB Pad (P01..P16).
 */
data class SmkPad(
    val index: Int,               // 0..15
    val label: String,
    val mode: PadMode = PadMode.NOTE,
    val noteOrCc: Int = 36,
    val channel: Int = 10,
    val chordType: ChordType = ChordType.MIN7,
    val accent: ControlAccent = ControlAccent.EMERALD,
    val toggled: Boolean = false
)

/**
 * Full SMK-37 mapping preset persisted in Room.
 */
data class SmkMappingPreset(
    val id: Long = 1L,
    val name: String = "M8 + FM-1 LIVE",
    val knobs: List<SmkControl> = defaultKnobs(),
    val faders: List<SmkControl> = defaultFaders(),
    val pads: List<SmkPad> = defaultPads()
) {
    companion object {
        fun defaultKnobs(): List<SmkControl> = listOf(
            SmkControl("K1", "MOD IDX", 74, 1, 76, target = FmMacroTarget.MOD_INDEX, accent = ControlAccent.CYAN),
            SmkControl("K2", "FEEDBK", 71, 1, 68, target = FmMacroTarget.FEEDBACK, accent = ControlAccent.CYAN),
            SmkControl("K3", "OP2 LVL", 73, 1, 80, target = FmMacroTarget.OP2_LEVEL, accent = ControlAccent.CYAN),
            SmkControl("K4", "OP4 LVL", 75, 1, 70, target = FmMacroTarget.OP4_LEVEL, accent = ControlAccent.CYAN),
            SmkControl("K5", "ATTACK", 76, 1, 95, target = FmMacroTarget.ATTACK, accent = ControlAccent.AMBER),
            SmkControl("K6", "RELEASE", 72, 1, 62, target = FmMacroTarget.RELEASE, accent = ControlAccent.AMBER),
            SmkControl("K7", "DETUNE", 77, 1, 32, target = FmMacroTarget.DETUNE_SPREAD, accent = ControlAccent.EMERALD),
            SmkControl("K8", "LFO AMT", 1, 1, 24, target = FmMacroTarget.LFO_DEPTH, accent = ControlAccent.EMERALD)
        )

        fun defaultFaders(): List<SmkControl> = listOf(
            SmkControl("F1", "OP1 CAR", 20, 1, 118, target = FmMacroTarget.OP1_LEVEL, accent = ControlAccent.CYAN),
            SmkControl("F2", "OP2 MOD", 21, 1, 78, target = FmMacroTarget.OP2_LEVEL, accent = ControlAccent.AMBER),
            SmkControl("F3", "OP3 CAR", 22, 1, 110, target = FmMacroTarget.OP3_LEVEL, accent = ControlAccent.CYAN),
            SmkControl("F4", "OP4 MOD", 23, 1, 84, target = FmMacroTarget.OP4_LEVEL, accent = ControlAccent.AMBER),
            SmkControl("F5", "OP5 CAR", 24, 1, 102, target = FmMacroTarget.OP5_LEVEL, accent = ControlAccent.CYAN),
            SmkControl("F6", "OP6 MOD", 25, 1, 72, target = FmMacroTarget.OP6_LEVEL, accent = ControlAccent.AMBER),
            SmkControl("F7", "M8 CC-A", 26, 2, 64, target = FmMacroTarget.MOD_INDEX, accent = ControlAccent.EMERALD),
            SmkControl("F8", "MASTER", 7, 1, 112, target = FmMacroTarget.MASTER_VOL, accent = ControlAccent.EMERALD)
        )

        fun defaultPads(): List<SmkPad> = listOf(
            SmkPad(0, "KICK", PadMode.NOTE, 36, 2, accent = ControlAccent.AMBER),
            SmkPad(1, "BASS C", PadMode.NOTE, 36, 3, accent = ControlAccent.CYAN),
            SmkPad(2, "BASS Eb", PadMode.NOTE, 39, 3, accent = ControlAccent.CYAN),
            SmkPad(3, "BASS G", PadMode.NOTE, 43, 3, accent = ControlAccent.CYAN),
            SmkPad(4, "Cm7", PadMode.CHORD, 60, 1, ChordType.MIN7, ControlAccent.EMERALD),
            SmkPad(5, "EbMaj7", PadMode.CHORD, 63, 1, ChordType.MAJ7, ControlAccent.EMERALD),
            SmkPad(6, "Fm9", PadMode.CHORD, 65, 1, ChordType.MIN9, ControlAccent.EMERALD),
            SmkPad(7, "G7sus4", PadMode.CHORD, 67, 1, ChordType.SUS4, ControlAccent.EMERALD),
            SmkPad(8, "MUTE T1", PadMode.M8_MUTE, 0, 2, accent = ControlAccent.AMBER),
            SmkPad(9, "MUTE T2", PadMode.M8_MUTE, 1, 2, accent = ControlAccent.AMBER),
            SmkPad(10, "MUTE T3", PadMode.M8_MUTE, 2, 2, accent = ControlAccent.AMBER),
            SmkPad(11, "MUTE T4", PadMode.M8_MUTE, 3, 2, accent = ControlAccent.AMBER),
            SmkPad(12, "BRIGHT", PadMode.CC_TOGGLE, 74, 1, accent = ControlAccent.CYAN),
            SmkPad(13, "FB MAX", PadMode.CC_TOGGLE, 71, 1, accent = ControlAccent.CYAN),
            SmkPad(14, "VIBRATO", PadMode.CC_TOGGLE, 1, 1, accent = ControlAccent.EMERALD),
            SmkPad(15, "CHORD L", PadMode.CC_TOGGLE, 64, 1, accent = ControlAccent.EMERALD)
        )
    }
}

enum class ChordType(val label: String, val intervals: List<Int>) {
    SINGLE("OFF", listOf(0)),
    MAJ("MAJ", listOf(0, 4, 7)),
    MIN("MIN", listOf(0, 3, 7)),
    MAJ7("MAJ7", listOf(0, 4, 7, 11)),
    MIN7("MIN7", listOf(0, 3, 7, 10)),
    MIN9("MIN9", listOf(0, 3, 7, 10, 14)),
    SUS4("SUS4", listOf(0, 5, 7, 10)),
    POWER("5TH", listOf(0, 7, 12))
}

enum class MidiNodeId(val label: String, val role: String, val isSource: Boolean, val isDest: Boolean) {
    SMK37_IN("SMK-37", "USB/BLE", true, false),
    M8_IN("M8 TRK", "USB/TRS", true, false),
    KEYS_TOUCH("37-KEY", "TOUCH", true, false),
    M8_SEQ("M8 SEQ", "INT", true, false),
    FM1_OUT("FM-1", "USB/BLE", false, true),
    M8_OUT("M8 MIDI", "USB/TRS", false, true),
    INTERNAL_FM("INT FM6", "AUDIO", false, true)
}

enum class MidiClockMode(val label: String) {
    INTERNAL("INT CLK"),
    SEND_M8("TX CLK"),
    SYNC_EXT("RX SYNC")
}

data class MidiDeviceSummary(
    val id: String,
    val name: String,
    val transport: String, // "USB-C", "BLE", "VIRTUAL"
    val hasInput: Boolean,
    val hasOutput: Boolean,
    val connected: Boolean,
    val matchedGear: String // "FM-1", "M8", "SMK-37", "GENERIC"
)

enum class MidiEventType(val label: String) {
    NOTE("NOTE"),
    CC("CC"),
    SYSEX("SYSEX"),
    CLOCK("CLK")
}

data class MidiHexEvent(
    val id: Long,
    val timestamp: String,
    val source: String,
    val dest: String,
    val type: MidiEventType,
    val hexBytes: String,
    val summary: String
)

object MidiNoteFormatter {
    private val names = arrayOf("C-", "C#", "D-", "D#", "E-", "F-", "F#", "G-", "G#", "A-", "A#", "B-")

    fun format(note: Int?): String {
        if (note == null || note !in 0..127) return "---"
        val octave = (note / 12) - 1
        return "${names[note % 12]}${octave.coerceIn(0, 9)}"
    }

    fun hex2(value: Int): String = String.format("%02X", value and 0xFF)
}
