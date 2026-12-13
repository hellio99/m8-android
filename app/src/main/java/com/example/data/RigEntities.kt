package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.ChordType
import com.example.model.ControlAccent
import com.example.model.FmMacroTarget
import com.example.model.FmPatch
import com.example.model.M8CcLane
import com.example.model.M8Project
import com.example.model.M8Step
import com.example.model.M8Track
import com.example.model.MidiClockMode
import com.example.model.OperatorState
import com.example.model.PadMode
import com.example.model.SmkControl
import com.example.model.SmkMappingPreset
import com.example.model.SmkPad
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "fm_patches")
data class FmPatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val algorithm: Int,
    val feedback: Int,
    val lfoSpeed: Int,
    val lfoDepth: Int,
    val transpose: Int,
    val operatorsJson: String,
    val isFactory: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "m8_projects")
data class M8ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val bpm: Int,
    val swing: Int,
    val tracksJson: String,
    val ccLanesJson: String,
    val updatedAt: Long
)

@Entity(tableName = "smk_presets")
data class SmkPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val knobsJson: String,
    val fadersJson: String,
    val padsJson: String,
    val updatedAt: Long
)

@Entity(tableName = "rig_routings")
data class RigRoutingEntity(
    @PrimaryKey val id: Long = 1L,
    val name: String,
    val clockMode: String,
    val routesJson: String,
    val fm1Channel: Int,
    val m8ControlChannel: Int,
    val smkChannel: Int,
    val updatedAt: Long
)

object RigJsonCodec {

    fun encodeOperators(ops: List<OperatorState>): String {
        val arr = JSONArray()
        ops.forEach { op ->
            arr.put(JSONObject().apply {
                put("id", op.id)
                put("enabled", op.enabled)
                put("coarseRatio", op.coarseRatio)
                put("fineRatio", op.fineRatio)
                put("detune", op.detune)
                put("outputLevel", op.outputLevel)
                put("velocitySens", op.velocitySens)
                put("r1", op.r1); put("r2", op.r2); put("r3", op.r3); put("r4", op.r4)
                put("l1", op.l1); put("l2", op.l2); put("l3", op.l3); put("l4", op.l4)
                put("fixedMode", op.fixedMode)
            })
        }
        return arr.toString()
    }

    fun decodeOperators(json: String): List<OperatorState> {
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                OperatorState(
                    id = o.optInt("id", i + 1),
                    enabled = o.optBoolean("enabled", true),
                    coarseRatio = o.optInt("coarseRatio", 1),
                    fineRatio = o.optInt("fineRatio", 0),
                    detune = o.optInt("detune", 7),
                    outputLevel = o.optInt("outputLevel", 99),
                    velocitySens = o.optInt("velocitySens", 2),
                    r1 = o.optInt("r1", 95), r2 = o.optInt("r2", 70),
                    r3 = o.optInt("r3", 55), r4 = o.optInt("r4", 60),
                    l1 = o.optInt("l1", 99), l2 = o.optInt("l2", 80),
                    l3 = o.optInt("l3", 60), l4 = o.optInt("l4", 0),
                    fixedMode = o.optBoolean("fixedMode", false)
                )
            }
        } catch (_: Exception) {
            FmPatch.defaultOperators()
        }
    }

    fun FmPatch.toEntity(): FmPatchEntity = FmPatchEntity(
        id = id,
        name = name,
        category = category,
        algorithm = algorithm,
        feedback = feedback,
        lfoSpeed = lfoSpeed,
        lfoDepth = lfoDepth,
        transpose = transpose,
        operatorsJson = encodeOperators(operators),
        isFactory = isFactory,
        updatedAt = updatedAt
    )

    fun FmPatchEntity.toModel(): FmPatch = FmPatch(
        id = id,
        name = name,
        category = category,
        algorithm = algorithm,
        feedback = feedback,
        lfoSpeed = lfoSpeed,
        lfoDepth = lfoDepth,
        transpose = transpose,
        operators = decodeOperators(operatorsJson),
        isFactory = isFactory,
        updatedAt = updatedAt
    )

    fun M8Project.toEntity(): M8ProjectEntity {
        val tracksArr = JSONArray()
        tracks.forEach { t ->
            val stepsArr = JSONArray()
            t.steps.forEach { s ->
                stepsArr.put(JSONObject().apply {
                    put("idx", s.stepIndex)
                    put("note", s.note ?: -1)
                    put("vel", s.velocity)
                    put("inst", s.instrument)
                    put("fx", s.fxCommand)
                    put("fxv", s.fxValue)
                })
            }
            val chainArr = JSONArray()
            t.chainPhrases.forEach { chainArr.put(it) }
            tracksArr.put(JSONObject().apply {
                put("idx", t.trackIndex)
                put("name", t.name)
                put("patchId", t.patchId)
                put("ch", t.midiChannel)
                put("muted", t.muted)
                put("soloed", t.soloed)
                put("chain", chainArr)
                put("steps", stepsArr)
            })
        }

        val lanesArr = JSONArray()
        ccLanes.forEach { lane ->
            val vals = JSONArray()
            lane.stepValues.forEach { vals.put(it) }
            lanesArr.put(JSONObject().apply {
                put("id", lane.id)
                put("label", lane.label)
                put("cc", lane.ccNumber)
                put("ch", lane.channel)
                put("target", lane.targetParam.name)
                put("vals", vals)
            })
        }

        return M8ProjectEntity(
            id = id,
            name = name,
            bpm = bpm,
            swing = swing,
            tracksJson = tracksArr.toString(),
            ccLanesJson = lanesArr.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun M8ProjectEntity.toModel(): M8Project {
        val parsedTracks = try {
            val arr = JSONArray(tracksJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val sArr = o.getJSONArray("steps")
                val steps = (0 until sArr.length()).map { si ->
                    val so = sArr.getJSONObject(si)
                    val rawNote = so.optInt("note", -1)
                    M8Step(
                        stepIndex = so.optInt("idx", si),
                        note = if (rawNote in 0..127) rawNote else null,
                        velocity = so.optInt("vel", 0x64),
                        instrument = so.optInt("inst", 0),
                        fxCommand = so.optString("fx", "---"),
                        fxValue = so.optInt("fxv", 0)
                    )
                }
                val cArr = o.optJSONArray("chain")
                val chains = if (cArr != null) (0 until cArr.length()).map { cArr.optInt(it, 0) } else listOf(0, 0, 1, 0)
                M8Track(
                    trackIndex = o.optInt("idx", i),
                    name = o.optString("name", "TRK ${i + 1}"),
                    patchId = o.optLong("patchId", 1L),
                    midiChannel = o.optInt("ch", i + 2),
                    muted = o.optBoolean("muted", false),
                    soloed = o.optBoolean("soloed", false),
                    chainPhrases = chains,
                    steps = steps
                )
            }
        } catch (_: Exception) {
            M8Project.defaultTracks()
        }

        val parsedLanes = try {
            val arr = JSONArray(ccLanesJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val vArr = o.getJSONArray("vals")
                val vals = (0 until vArr.length()).map { vArr.optInt(it, 64) }
                val target = runCatching { FmMacroTarget.valueOf(o.optString("target")) }
                    .getOrDefault(FmMacroTarget.MOD_INDEX)
                M8CcLane(
                    id = o.optString("id", "CC${'A' + i}"),
                    label = o.optString("label", "CC"),
                    ccNumber = o.optInt("cc", 74),
                    channel = o.optInt("ch", 1),
                    targetParam = target,
                    stepValues = vals
                )
            }
        } catch (_: Exception) {
            M8Project.defaultCcLanes()
        }

        return M8Project(
            id = id,
            name = name,
            bpm = bpm,
            swing = swing,
            tracks = parsedTracks,
            ccLanes = parsedLanes
        )
    }

    fun SmkMappingPreset.toEntity(): SmkPresetEntity {
        fun encodeControls(list: List<SmkControl>): String {
            val arr = JSONArray()
            list.forEach { c ->
                arr.put(JSONObject().apply {
                    put("id", c.id)
                    put("label", c.label)
                    put("cc", c.ccNumber)
                    put("ch", c.channel)
                    put("val", c.value)
                    put("min", c.minVal)
                    put("max", c.maxVal)
                    put("target", c.target.name)
                    put("accent", c.accent.name)
                })
            }
            return arr.toString()
        }

        val padsArr = JSONArray()
        pads.forEach { p ->
            padsArr.put(JSONObject().apply {
                put("idx", p.index)
                put("label", p.label)
                put("mode", p.mode.name)
                put("val", p.noteOrCc)
                put("ch", p.channel)
                put("chord", p.chordType.name)
                put("accent", p.accent.name)
                put("toggled", p.toggled)
            })
        }
        return SmkPresetEntity(
            id = id,
            name = name,
            knobsJson = encodeControls(knobs),
            fadersJson = encodeControls(faders),
            padsJson = padsArr.toString(),
            updatedAt = System.currentTimeMillis()
        )
    }

    fun SmkPresetEntity.toModel(): SmkMappingPreset {
        fun decodeControls(json: String, fallback: List<SmkControl>): List<SmkControl> = try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SmkControl(
                    id = o.optString("id", "C${i + 1}"),
                    label = o.optString("label", "CTRL"),
                    ccNumber = o.optInt("cc", 74),
                    channel = o.optInt("ch", 1),
                    value = o.optInt("val", 64),
                    minVal = o.optInt("min", 0),
                    maxVal = o.optInt("max", 127),
                    target = runCatching { FmMacroTarget.valueOf(o.optString("target")) }.getOrDefault(FmMacroTarget.MOD_INDEX),
                    accent = runCatching { ControlAccent.valueOf(o.optString("accent")) }.getOrDefault(ControlAccent.EMERALD)
                )
            }
        } catch (_: Exception) {
            fallback
        }

        val parsedPads = try {
            val arr = JSONArray(padsJson)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SmkPad(
                    index = o.optInt("idx", i),
                    label = o.optString("label", "P${i + 1}"),
                    mode = runCatching { PadMode.valueOf(o.optString("mode")) }.getOrDefault(PadMode.NOTE),
                    noteOrCc = o.optInt("val", 36 + i),
                    channel = o.optInt("ch", 10),
                    chordType = runCatching { ChordType.valueOf(o.optString("chord")) }.getOrDefault(ChordType.MIN7),
                    accent = runCatching { ControlAccent.valueOf(o.optString("accent")) }.getOrDefault(ControlAccent.EMERALD),
                    toggled = o.optBoolean("toggled", false)
                )
            }
        } catch (_: Exception) {
            SmkMappingPreset.defaultPads()
        }

        return SmkMappingPreset(
            id = id,
            name = name,
            knobs = decodeControls(knobsJson, SmkMappingPreset.defaultKnobs()),
            faders = decodeControls(fadersJson, SmkMappingPreset.defaultFaders()),
            pads = parsedPads
        )
    }

    fun encodeRoutes(routes: Set<String>): String {
        val arr = JSONArray()
        routes.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeRoutes(json: String): Set<String> = try {
        val arr = JSONArray(json)
        (0 until arr.length()).map { arr.getString(it) }.toSet()
    } catch (_: Exception) {
        defaultRoutes()
    }

    fun defaultRoutes(): Set<String> = setOf(
        "SMK37_IN->FM1_OUT",
        "SMK37_IN->M8_OUT",
        "SMK37_IN->INTERNAL_FM",
        "M8_IN->FM1_OUT",
        "M8_IN->INTERNAL_FM",
        "KEYS_TOUCH->FM1_OUT",
        "KEYS_TOUCH->INTERNAL_FM",
        "M8_SEQ->FM1_OUT",
        "M8_SEQ->M8_OUT",
        "M8_SEQ->INTERNAL_FM"
    )

    fun defaultRoutingEntity(): RigRoutingEntity = RigRoutingEntity(
        id = 1L,
        name = "FM-1 + M8 + SMK-37 LIVE",
        clockMode = MidiClockMode.SEND_M8.name,
        routesJson = encodeRoutes(defaultRoutes()),
        fm1Channel = 1,
        m8ControlChannel = 2,
        smkChannel = 1,
        updatedAt = System.currentTimeMillis()
    )
}
