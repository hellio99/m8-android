package com.example.synth

import com.example.model.FmPatch
import com.example.model.OperatorState

/**
 * Authentic Yamaha DX7 / M-VAVE FM-1 SysEx codec.
 *
 * Supports:
 * - Encoding single FmPatch -> 163-byte VCED SysEx dump:
 *   [F0 43 0n 00 01 1B] + [155 parameter bytes] + [7-bit 2's complement checksum] + [F7]
 * - Decoding 163-byte VCED single-voice .syx files
 * - Decoding 4104-byte VMEM 32-voice packed bank .syx files
 * - Generating single-parameter live SysEx messages (F0 43 1n pp vv F7) for real-time FM-1 editing
 */
object Dx7SysExCodec {

    private const val SYSEX_START = 0xF0.toByte()
    private const val YAMAHA_ID = 0x43.toByte()
    private const val SYSEX_END = 0xF7.toByte()

    /**
     * Encodes an [FmPatch] into a standard 163-byte Yamaha DX7 / M-VAVE FM-1 single-voice SysEx message.
     */
    fun encodeSingleVoice(patch: FmPatch, channel: Int = 0): ByteArray {
        val data = ByteArray(155)
        // DX7 VCED stores operators in reverse order: OP6 at offset 0, OP5 at 21, ..., OP1 at 105
        val opsById = patch.operators.associateBy { it.id }
        for (slot in 0 until 6) {
            val opNum = 6 - slot
            val op = opsById[opNum] ?: OperatorState(id = opNum)
            val base = slot * 21
            data[base + 0] = op.r1.coerceIn(0, 99).toByte()
            data[base + 1] = op.r2.coerceIn(0, 99).toByte()
            data[base + 2] = op.r3.coerceIn(0, 99).toByte()
            data[base + 3] = op.r4.coerceIn(0, 99).toByte()
            data[base + 4] = op.l1.coerceIn(0, 99).toByte()
            data[base + 5] = op.l2.coerceIn(0, 99).toByte()
            data[base + 6] = op.l3.coerceIn(0, 99).toByte()
            data[base + 7] = op.l4.coerceIn(0, 99).toByte()
            data[base + 8] = 39 // Keyboard Level Scaling Break Point (C3)
            data[base + 9] = 0  // Left depth
            data[base + 10] = 0 // Right depth
            data[base + 11] = 0 // Left curve
            data[base + 12] = 0 // Right curve
            data[base + 13] = 0 // Rate scaling
            data[base + 14] = 0 // Amp mod sensitivity
            data[base + 15] = op.velocitySens.coerceIn(0, 7).toByte()
            data[base + 16] = (if (op.enabled) op.outputLevel else 0).coerceIn(0, 99).toByte()
            data[base + 17] = (if (op.fixedMode) 1 else 0).toByte()
            data[base + 18] = op.coarseRatio.coerceIn(0, 31).toByte()
            data[base + 19] = op.fineRatio.coerceIn(0, 99).toByte()
            data[base + 20] = op.detune.coerceIn(0, 14).toByte()
        }

        // Pitch EG (bytes 126..133): flat pitch
        data[126] = 99; data[127] = 99; data[128] = 99; data[129] = 99
        data[130] = 50; data[131] = 50; data[132] = 50; data[133] = 50

        // Global voice parameters (bytes 134..144)
        data[134] = (patch.algorithm - 1).coerceIn(0, 31).toByte()
        data[135] = patch.feedback.coerceIn(0, 7).toByte()
        data[136] = 1 // Osc Key Sync
        data[137] = patch.lfoSpeed.coerceIn(0, 99).toByte()
        data[138] = 0 // LFO Delay
        data[139] = patch.lfoDepth.coerceIn(0, 99).toByte() // Pitch Mod Depth
        data[140] = 0 // Amp Mod Depth
        data[141] = 1 // LFO Sync
        data[142] = 0 // LFO Wave (Triangle)
        data[143] = 3 // Pitch Mod Sensitivity
        data[144] = patch.transpose.coerceIn(0, 48).toByte()

        // 10-character ASCII patch name (bytes 145..154)
        val paddedName = patch.name.uppercase().padEnd(10, ' ').take(10)
        for (i in 0 until 10) {
            val code = paddedName[i].code.coerceIn(32, 126)
            data[145 + i] = code.toByte()
        }

        val out = ByteArray(163)
        out[0] = SYSEX_START
        out[1] = YAMAHA_ID
        out[2] = (channel and 0x0F).toByte()
        out[3] = 0x00 // Format 0: 1-voice VCED
        out[4] = 0x01 // Byte count MSB (155 = 0x01 0x1B)
        out[5] = 0x1B // Byte count LSB
        System.arraycopy(data, 0, out, 6, 155)
        out[161] = computeChecksum(data)
        out[162] = SYSEX_END
        return out
    }

    /**
     * Generates a 7-byte DX7 real-time single-parameter change SysEx message:
     * F0 43 1n gg pp vv F7
     */
    fun encodeParameterChange(paramNumber: Int, value: Int, channel: Int = 0): ByteArray {
        val group = ((paramNumber shr 7) and 0x03)
        val param = paramNumber and 0x7F
        return byteArrayOf(
            SYSEX_START,
            YAMAHA_ID,
            (0x10 or (channel and 0x0F)).toByte(),
            group.toByte(),
            param.toByte(),
            (value and 0x7F).toByte(),
            SYSEX_END
        )
    }

    /**
     * Decodes either a 163-byte DX7 single-voice .syx or a 4104-byte 32-voice DX7 bank .syx file.
     */
    fun decodeSysEx(bytes: ByteArray): List<FmPatch> {
        if (bytes.size < 160) return emptyList()
        // Check for 32-voice VMEM bulk bank (4104 bytes: 6 header + 4096 data + checksum + F7)
        if (bytes.size >= 4104 && bytes[0] == SYSEX_START && bytes[1] == YAMAHA_ID && bytes[3] == 0x09.toByte()) {
            return decodePacked32Bank(bytes, dataOffset = 6)
        }
        // Raw headerless 4096-byte 32-voice dump
        if (bytes.size == 4096) {
            return decodePacked32Bank(bytes, dataOffset = 0)
        }
        // Standard 163-byte single-voice VCED
        if (bytes.size >= 163 && bytes[0] == SYSEX_START && bytes[1] == YAMAHA_ID) {
            return listOf(decodeSingleVoiceData(bytes, offset = 6))
        }
        // Headerless 155-byte single voice
        if (bytes.size >= 155) {
            return listOf(decodeSingleVoiceData(bytes, offset = 0))
        }
        return emptyList()
    }

    private fun decodeSingleVoiceData(bytes: ByteArray, offset: Int): FmPatch {
        val ops = mutableListOf<OperatorState>()
        for (slot in 0 until 6) {
            val opNum = 6 - slot
            val base = offset + slot * 21
            ops += OperatorState(
                id = opNum,
                enabled = (bytes[base + 16].toInt() and 0x7F) > 0,
                r1 = (bytes[base + 0].toInt() and 0x7F).coerceIn(0, 99),
                r2 = (bytes[base + 1].toInt() and 0x7F).coerceIn(0, 99),
                r3 = (bytes[base + 2].toInt() and 0x7F).coerceIn(0, 99),
                r4 = (bytes[base + 3].toInt() and 0x7F).coerceIn(0, 99),
                l1 = (bytes[base + 4].toInt() and 0x7F).coerceIn(0, 99),
                l2 = (bytes[base + 5].toInt() and 0x7F).coerceIn(0, 99),
                l3 = (bytes[base + 6].toInt() and 0x7F).coerceIn(0, 99),
                l4 = (bytes[base + 7].toInt() and 0x7F).coerceIn(0, 99),
                velocitySens = (bytes[base + 15].toInt() and 0x07).coerceIn(0, 7),
                outputLevel = (bytes[base + 16].toInt() and 0x7F).coerceIn(0, 99),
                fixedMode = (bytes[base + 17].toInt() and 0x01) == 1,
                coarseRatio = (bytes[base + 18].toInt() and 0x1F).coerceIn(0, 31),
                fineRatio = (bytes[base + 19].toInt() and 0x7F).coerceIn(0, 99),
                detune = (bytes[base + 20].toInt() and 0x0F).coerceIn(0, 14)
            )
        }
        val nameChars = CharArray(10) { i ->
            val b = bytes[offset + 145 + i].toInt() and 0x7F
            if (b in 32..126) b.toChar() else ' '
        }
        val cleanName = String(nameChars).trim().ifBlank { "DX7 VOICE" }
        return FmPatch(
            name = cleanName,
            category = "SYSEX",
            algorithm = ((bytes[offset + 134].toInt() and 0x1F) + 1).coerceIn(1, 32),
            feedback = (bytes[offset + 135].toInt() and 0x07).coerceIn(0, 7),
            lfoSpeed = (bytes[offset + 137].toInt() and 0x7F).coerceIn(0, 99),
            lfoDepth = (bytes[offset + 139].toInt() and 0x7F).coerceIn(0, 99),
            transpose = (bytes[offset + 144].toInt() and 0x7F).coerceIn(0, 48),
            operators = ops.sortedBy { it.id }
        )
    }

    /**
     * Unpacks Yamaha DX7 32-voice VMEM packed format (128 bytes per voice, 17 bytes per operator).
     */
    private fun decodePacked32Bank(bytes: ByteArray, dataOffset: Int): List<FmPatch> {
        val result = mutableListOf<FmPatch>()
        for (v in 0 until 32) {
            val vBase = dataOffset + v * 128
            if (vBase + 128 > bytes.size) break
            val ops = mutableListOf<OperatorState>()
            for (slot in 0 until 6) {
                val opNum = 6 - slot
                val base = vBase + slot * 17
                val b12 = bytes[base + 12].toInt() and 0xFF
                val b13 = bytes[base + 13].toInt() and 0xFF
                val b15 = bytes[base + 15].toInt() and 0xFF
                val outLevel = (bytes[base + 14].toInt() and 0x7F).coerceIn(0, 99)
                ops += OperatorState(
                    id = opNum,
                    enabled = outLevel > 0,
                    r1 = (bytes[base + 0].toInt() and 0x7F).coerceIn(0, 99),
                    r2 = (bytes[base + 1].toInt() and 0x7F).coerceIn(0, 99),
                    r3 = (bytes[base + 2].toInt() and 0x7F).coerceIn(0, 99),
                    r4 = (bytes[base + 3].toInt() and 0x7F).coerceIn(0, 99),
                    l1 = (bytes[base + 4].toInt() and 0x7F).coerceIn(0, 99),
                    l2 = (bytes[base + 5].toInt() and 0x7F).coerceIn(0, 99),
                    l3 = (bytes[base + 6].toInt() and 0x7F).coerceIn(0, 99),
                    l4 = (bytes[base + 7].toInt() and 0x7F).coerceIn(0, 99),
                    detune = ((b12 shr 3) and 0x0F).coerceIn(0, 14),
                    velocitySens = ((b13 shr 2) and 0x07).coerceIn(0, 7),
                    outputLevel = outLevel,
                    fixedMode = (b15 and 0x01) == 1,
                    coarseRatio = ((b15 shr 1) and 0x1F).coerceIn(0, 31),
                    fineRatio = (bytes[base + 16].toInt() and 0x7F).coerceIn(0, 99)
                )
            }
            val alg = ((bytes[vBase + 110].toInt() and 0x1F) + 1).coerceIn(1, 32)
            val fb = (bytes[vBase + 111].toInt() and 0x07).coerceIn(0, 7)
            val lfoSpd = (bytes[vBase + 112].toInt() and 0x7F).coerceIn(0, 99)
            val lfoPmd = (bytes[vBase + 114].toInt() and 0x7F).coerceIn(0, 99)
            val transpose = (bytes[vBase + 117].toInt() and 0x7F).coerceIn(0, 48)
            val nameChars = CharArray(10) { i ->
                val b = bytes[vBase + 118 + i].toInt() and 0x7F
                if (b in 32..126) b.toChar() else ' '
            }
            val name = String(nameChars).trim().ifBlank { "BANK #${v + 1}" }
            result += FmPatch(
                name = name,
                category = "SYX BANK",
                algorithm = alg,
                feedback = fb,
                lfoSpeed = lfoSpd,
                lfoDepth = lfoPmd,
                transpose = transpose,
                operators = ops.sortedBy { it.id }
            )
        }
        return result
    }

    fun formatHexPreview(bytes: ByteArray, maxBytes: Int = 18): String {
        val slice = bytes.take(maxBytes)
        val body = slice.joinToString(" ") { String.format("%02X", it.toInt() and 0xFF) }
        return if (bytes.size > maxBytes) "$body … F7 (${bytes.size}B)" else body
    }

    private fun computeChecksum(data: ByteArray): Byte {
        var sum = 0
        for (b in data) {
            sum += (b.toInt() and 0x7F)
        }
        return ((128 - (sum and 0x7F)) and 0x7F).toByte()
    }
}
