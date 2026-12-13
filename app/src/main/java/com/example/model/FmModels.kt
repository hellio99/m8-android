package com.example.model

import kotlin.math.pow

/**
 * Single FM operator parameter state matching DX7 / M-VAVE FM-1 semantics.
 * Operator numbers are 1..6 (OP1..OP6).
 */
data class OperatorState(
    val id: Int, // 1..6
    val enabled: Boolean = true,
    val coarseRatio: Int = 1, // 0..31 (0 -> 0.5x, 1..31 -> 1.0x..31.0x)
    val fineRatio: Int = 0,   // 0..99 (adds 0.00..0.99 * coarse)
    val detune: Int = 7,      // 0..14 (center = 7 -> 0 cents, -7..+7)
    val outputLevel: Int = 99,// 0..99
    val velocitySens: Int = 2,// 0..7
    val r1: Int = 95,         // Attack rate 0..99
    val r2: Int = 72,         // Decay 1 rate 0..99
    val r3: Int = 55,         // Decay 2 rate 0..99
    val r4: Int = 62,         // Release rate 0..99
    val l1: Int = 99,         // Peak level 0..99
    val l2: Int = 82,         // Break level 0..99
    val l3: Int = 65,         // Sustain level 0..99
    val l4: Int = 0,          // End level 0..99
    val fixedMode: Boolean = false
) {
    fun frequencyRatio(): Float {
        val base = if (coarseRatio == 0) 0.5f else coarseRatio.toFloat()
        val fineMult = 1f + (fineRatio / 100f)
        val detuneCents = (detune - 7) * 2.5f
        val detuneMult = 2.0.pow(detuneCents / 1200.0).toFloat()
        return base * fineMult * detuneMult
    }

    fun ratioLabel(): String {
        val base = if (coarseRatio == 0) 0.5f else coarseRatio.toFloat()
        val combined = base * (1f + fineRatio / 100f)
        return String.format("%.2fx", combined)
    }
}

/**
 * Complete 6-operator FM patch compatible with Yamaha DX7 & M-VAVE FM-1.
 */
data class FmPatch(
    val id: Long = 0L,
    val name: String = "NEON EP 01",
    val category: String = "KEYS",
    val algorithm: Int = 5, // 1..32
    val feedback: Int = 5,  // 0..7
    val lfoSpeed: Int = 35, // 0..99
    val lfoDepth: Int = 18, // 0..99
    val transpose: Int = 24,// 0..48 (24 = C3)
    val operators: List<OperatorState> = defaultOperators(),
    val isFactory: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        fun defaultOperators(): List<OperatorState> = listOf(
            OperatorState(id = 1, coarseRatio = 1, outputLevel = 99, r1 = 96, r2 = 55, r3 = 38, r4 = 58, l1 = 99, l2 = 78, l3 = 42, l4 = 0),
            OperatorState(id = 2, coarseRatio = 14, outputLevel = 62, r1 = 99, r2 = 78, r3 = 52, r4 = 68, l1 = 99, l2 = 45, l3 = 0, l4 = 0),
            OperatorState(id = 3, coarseRatio = 1, detune = 8, outputLevel = 92, r1 = 94, r2 = 50, r3 = 32, r4 = 54, l1 = 99, l2 = 80, l3 = 48, l4 = 0),
            OperatorState(id = 4, coarseRatio = 1, outputLevel = 70, r1 = 92, r2 = 62, r3 = 45, r4 = 60, l1 = 99, l2 = 60, l3 = 20, l4 = 0),
            OperatorState(id = 5, coarseRatio = 1, detune = 6, outputLevel = 84, r1 = 95, r2 = 56, r3 = 35, r4 = 56, l1 = 99, l2 = 70, l3 = 35, l4 = 0),
            OperatorState(id = 6, coarseRatio = 7, outputLevel = 58, r1 = 99, r2 = 82, r3 = 64, r4 = 72, l1 = 99, l2 = 30, l3 = 0, l4 = 0)
        )
    }
}

/**
 * Routing topology for a single DX7 / FM-1 algorithm (1..32).
 * Operators are 1-indexed (1..6).
 * [modulations] maps targetOp -> list of sourceOps modulating it.
 * [carriers] are operators summed to audio output.
 * [feedbackOp] is the operator with self-feedback (or source of feedback loop).
 * [nodePositions] stores normalized (x, y) coordinates in 0..1 space for the visual diagram.
 */
data class FmAlgorithmSpec(
    val number: Int,
    val name: String,
    val carriers: List<Int>,
    val modulations: Map<Int, List<Int>>,
    val feedbackOp: Int,
    val nodePositions: Map<Int, Pair<Float, Float>>
)

/**
 * All 32 classic Yamaha DX7 / M-VAVE FM-1 algorithms with authentic routing topologies.
 */
object Dx7Algorithms {

    val all: List<FmAlgorithmSpec> = listOf(
        algo(1, "Dual Stack 2+4", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4), 4 to listOf(5), 5 to listOf(6)), 6),
        algo(2, "Dual Stack FB2", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4), 4 to listOf(5), 5 to listOf(6)), 2),
        algo(3, "Twin 3-Op Stacks", listOf(1, 4), mapOf(1 to listOf(2), 2 to listOf(3), 4 to listOf(5), 5 to listOf(6)), 6),
        algo(4, "Twin 3-Op Loop", listOf(1, 4), mapOf(1 to listOf(2), 2 to listOf(3), 4 to listOf(5), 5 to listOf(6)), 6),
        algo(5, "Triple Pair EP", listOf(1, 3, 5), mapOf(1 to listOf(2), 3 to listOf(4), 5 to listOf(6)), 6),
        algo(6, "Triple Pair Loop", listOf(1, 3, 5), mapOf(1 to listOf(2), 3 to listOf(4), 5 to listOf(6)), 6),
        algo(7, "Branch Bell", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4, 5), 5 to listOf(6)), 6),
        algo(8, "Branch Bell FB4", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4, 5), 5 to listOf(6)), 4),
        algo(9, "Branch Bell FB2", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4, 5), 5 to listOf(6)), 2),
        algo(10, "Y-Stack High", listOf(1, 4), mapOf(1 to listOf(2), 2 to listOf(3), 4 to listOf(5, 6)), 3),
        algo(11, "Y-Stack FB6", listOf(1, 4), mapOf(1 to listOf(2), 2 to listOf(3), 4 to listOf(5, 6)), 6),
        algo(12, "Triple Mod Brass", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4, 5, 6)), 2),
        algo(13, "Triple Mod FB6", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4, 5, 6)), 6),
        algo(14, "Double-Y Stack", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4), 4 to listOf(5, 6)), 6),
        algo(15, "Double-Y FB2", listOf(1, 3), mapOf(1 to listOf(2), 3 to listOf(4), 4 to listOf(5, 6)), 2),
        algo(16, "Trident Bass", listOf(1), mapOf(1 to listOf(2, 3, 5), 3 to listOf(4), 5 to listOf(6)), 6),
        algo(17, "Trident Bass FB2", listOf(1), mapOf(1 to listOf(2, 3, 5), 3 to listOf(4), 5 to listOf(6)), 2),
        algo(18, "Deep Cascade", listOf(1), mapOf(1 to listOf(2, 3, 4), 4 to listOf(5), 5 to listOf(6)), 3),
        algo(19, "Split Carrier 6", listOf(1, 4, 5), mapOf(1 to listOf(2), 2 to listOf(3), 4 to listOf(6), 5 to listOf(6)), 6),
        algo(20, "Split Twin Pair", listOf(1, 2, 4), mapOf(1 to listOf(3), 2 to listOf(3), 4 to listOf(5, 6)), 3),
        algo(21, "Quad Split", listOf(1, 2, 4, 5), mapOf(1 to listOf(3), 2 to listOf(3), 4 to listOf(6), 5 to listOf(6)), 3),
        algo(22, "Triple Fan Out", listOf(1, 3, 4, 5), mapOf(1 to listOf(2), 3 to listOf(6), 4 to listOf(6), 5 to listOf(6)), 6),
        algo(23, "Solo + Fan 3", listOf(1, 2, 4, 5), mapOf(2 to listOf(3), 4 to listOf(6), 5 to listOf(6)), 6),
        algo(24, "Dual Pure + Fan", listOf(1, 2, 3, 4, 5), mapOf(3 to listOf(6), 4 to listOf(6), 5 to listOf(6)), 6),
        algo(25, "Triple Pure + Pair", listOf(1, 2, 3, 4, 5), mapOf(4 to listOf(6), 5 to listOf(6)), 6),
        algo(26, "Pure + Pair + Y", listOf(1, 2, 4), mapOf(2 to listOf(3), 4 to listOf(5, 6)), 6),
        algo(27, "Pure + Pair + Y3", listOf(1, 2, 4), mapOf(2 to listOf(3), 4 to listOf(5, 6)), 3),
        algo(28, "Pure + 3-Stack", listOf(1, 3, 6), mapOf(1 to listOf(2), 3 to listOf(4), 4 to listOf(5)), 5),
        algo(29, "Quad Organ", listOf(1, 2, 3, 5), mapOf(3 to listOf(4), 5 to listOf(6)), 6),
        algo(30, "Triple Pure + 3", listOf(1, 2, 3, 6), mapOf(3 to listOf(4), 4 to listOf(5)), 5),
        algo(31, "5-Carrier Organ", listOf(1, 2, 3, 4, 5), mapOf(5 to listOf(6)), 6),
        algo(32, "6-Op Additive", listOf(1, 2, 3, 4, 5, 6), emptyMap(), 6)
    )

    fun get(number: Int): FmAlgorithmSpec = all[(number - 1).coerceIn(0, 31)]

    private fun algo(
        number: Int,
        name: String,
        carriers: List<Int>,
        modulations: Map<Int, List<Int>>,
        feedbackOp: Int
    ): FmAlgorithmSpec {
        // Compute clean hierarchical coordinates (carriers on bottom row, modulators stacked above)
        val depthMap = mutableMapOf<Int, Int>()
        fun depthOf(op: Int, visited: Set<Int> = emptySet()): Int {
            depthMap[op]?.let { return it }
            if (op in carriers) {
                depthMap[op] = 0
                return 0
            }
            var best = 1
            for ((target, sources) in modulations) {
                if (op in sources && target !in visited) {
                    best = maxOf(best, depthOf(target, visited + op) + 1)
                }
            }
            depthMap[op] = best
            return best
        }
        (1..6).forEach { depthOf(it) }
        val maxDepth = (depthMap.values.maxOrNull() ?: 1).coerceAtLeast(1)
        val grouped = (1..6).groupBy { depthMap[it] ?: 0 }
        val positions = mutableMapOf<Int, Pair<Float, Float>>()
        for ((depth, ops) in grouped) {
            val sorted = ops.sorted()
            val y = 0.84f - (depth.toFloat() / maxDepth.toFloat()) * 0.66f
            sorted.forEachIndexed { idx, op ->
                val x = (idx + 1f) / (sorted.size + 1f)
                positions[op] = x to y
            }
        }
        return FmAlgorithmSpec(number, name, carriers, modulations, feedbackOp, positions)
    }
}

/**
 * Curated starter bank of 8 distinctive M-VAVE FM-1 / DX7 patches so the app sounds great immediately.
 */
object FactoryPatches {
    val patches: List<FmPatch> = listOf(
        FmPatch(
            id = 1,
            name = "E.PIANO 1 ",
            category = "KEYS",
            algorithm = 5,
            feedback = 5,
            lfoSpeed = 32,
            lfoDepth = 10,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 99, 2, 96, 52, 34, 56, 99, 76, 40, 0),
                OperatorState(2, true, 14, 0, 7, 64, 5, 99, 76, 54, 68, 99, 32, 0, 0),
                OperatorState(3, true, 1, 0, 8, 92, 2, 95, 48, 30, 54, 99, 80, 44, 0),
                OperatorState(4, true, 1, 0, 7, 68, 3, 94, 64, 46, 62, 99, 55, 18, 0),
                OperatorState(5, true, 1, 0, 6, 86, 2, 95, 50, 32, 55, 99, 72, 36, 0),
                OperatorState(6, true, 7, 0, 7, 56, 4, 99, 82, 62, 70, 99, 24, 0, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 2,
            name = "SOLID BASS",
            category = "BASS",
            algorithm = 16,
            feedback = 6,
            lfoSpeed = 20,
            lfoDepth = 4,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 99, 2, 98, 66, 48, 68, 99, 88, 72, 0),
                OperatorState(2, true, 1, 0, 7, 82, 4, 99, 78, 62, 74, 99, 52, 16, 0),
                OperatorState(3, true, 2, 0, 7, 74, 3, 99, 72, 58, 70, 99, 44, 12, 0),
                OperatorState(4, true, 4, 0, 7, 60, 4, 99, 84, 68, 78, 99, 25, 0, 0),
                OperatorState(5, true, 1, 0, 8, 70, 3, 98, 74, 60, 72, 99, 48, 15, 0),
                OperatorState(6, true, 1, 0, 6, 66, 2, 99, 80, 64, 76, 99, 36, 8, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 3,
            name = "TUBULAR BL",
            category = "BELL",
            algorithm = 5,
            feedback = 4,
            lfoSpeed = 24,
            lfoDepth = 8,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 96, 2, 99, 44, 28, 36, 99, 72, 22, 0),
                OperatorState(2, true, 3, 50, 7, 84, 4, 99, 52, 34, 42, 99, 58, 12, 0),
                OperatorState(3, true, 2, 0, 8, 86, 2, 99, 48, 30, 38, 99, 66, 18, 0),
                OperatorState(4, true, 7, 0, 7, 76, 4, 99, 64, 42, 48, 99, 40, 6, 0),
                OperatorState(5, true, 1, 0, 6, 80, 2, 99, 42, 26, 34, 99, 68, 14, 0),
                OperatorState(6, true, 11, 0, 7, 62, 5, 99, 78, 56, 60, 99, 20, 0, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 4,
            name = "POLY BRASS",
            category = "BRASS",
            algorithm = 12,
            feedback = 7,
            lfoSpeed = 42,
            lfoDepth = 14,
            operators = listOf(
                OperatorState(1, true, 1, 0, 8, 94, 2, 68, 56, 48, 60, 99, 88, 82, 0),
                OperatorState(2, true, 1, 0, 7, 84, 3, 62, 52, 46, 58, 99, 80, 68, 0),
                OperatorState(3, true, 1, 0, 6, 96, 2, 70, 58, 50, 62, 99, 90, 84, 0),
                OperatorState(4, true, 1, 0, 7, 74, 4, 60, 54, 44, 58, 99, 74, 58, 0),
                OperatorState(5, true, 2, 0, 7, 64, 3, 66, 58, 48, 60, 99, 64, 42, 0),
                OperatorState(6, true, 3, 0, 7, 52, 4, 72, 62, 52, 64, 99, 50, 30, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 5,
            name = "GLASS PAD ",
            category = "PAD",
            algorithm = 32,
            feedback = 3,
            lfoSpeed = 28,
            lfoDepth = 22,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 88, 1, 46, 40, 34, 38, 99, 92, 86, 0),
                OperatorState(2, true, 1, 0, 9, 84, 1, 42, 38, 32, 36, 99, 90, 84, 0),
                OperatorState(3, true, 2, 0, 5, 72, 2, 50, 44, 36, 40, 99, 84, 76, 0),
                OperatorState(4, true, 3, 0, 8, 60, 2, 40, 36, 30, 34, 99, 76, 66, 0),
                OperatorState(5, true, 4, 0, 6, 54, 2, 48, 42, 34, 38, 99, 70, 58, 0),
                OperatorState(6, true, 6, 0, 7, 48, 3, 56, 46, 38, 42, 99, 62, 48, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 6,
            name = "FM KICK 8 ",
            category = "PERC",
            algorithm = 1,
            feedback = 7,
            lfoSpeed = 10,
            lfoDepth = 0,
            operators = listOf(
                OperatorState(1, true, 0, 0, 7, 99, 3, 99, 84, 72, 80, 99, 60, 0, 0),
                OperatorState(2, true, 1, 0, 7, 90, 4, 99, 92, 82, 86, 99, 25, 0, 0),
                OperatorState(3, true, 0, 0, 7, 92, 3, 99, 88, 76, 84, 99, 50, 0, 0),
                OperatorState(4, true, 2, 0, 7, 78, 4, 99, 94, 84, 88, 99, 18, 0, 0),
                OperatorState(5, true, 5, 0, 7, 68, 5, 99, 96, 88, 90, 99, 10, 0, 0),
                OperatorState(6, true, 9, 0, 7, 72, 5, 99, 98, 90, 92, 99, 8, 0, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 7,
            name = "CRYSTAL PL",
            category = "PLUCK",
            algorithm = 7,
            feedback = 5,
            lfoSpeed = 38,
            lfoDepth = 12,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 96, 3, 99, 72, 54, 64, 99, 54, 10, 0),
                OperatorState(2, true, 3, 0, 7, 76, 4, 99, 82, 66, 72, 99, 36, 0, 0),
                OperatorState(3, true, 2, 0, 8, 90, 3, 99, 68, 50, 60, 99, 60, 14, 0),
                OperatorState(4, true, 5, 0, 7, 64, 4, 99, 84, 68, 74, 99, 28, 0, 0),
                OperatorState(5, true, 4, 0, 6, 70, 4, 99, 78, 62, 68, 99, 34, 4, 0),
                OperatorState(6, true, 8, 0, 7, 58, 5, 99, 88, 74, 80, 99, 20, 0, 0)
            ),
            isFactory = true
        ),
        FmPatch(
            id = 8,
            name = "ACID LEAD ",
            category = "LEAD",
            algorithm = 18,
            feedback = 7,
            lfoSpeed = 48,
            lfoDepth = 18,
            operators = listOf(
                OperatorState(1, true, 1, 0, 7, 99, 2, 96, 62, 48, 66, 99, 88, 76, 0),
                OperatorState(2, true, 1, 0, 8, 86, 4, 94, 70, 56, 70, 99, 64, 34, 0),
                OperatorState(3, true, 2, 0, 7, 82, 4, 96, 74, 58, 72, 99, 58, 28, 0),
                OperatorState(4, true, 3, 0, 6, 76, 3, 92, 68, 52, 68, 99, 60, 30, 0),
                OperatorState(5, true, 1, 0, 7, 72, 3, 95, 76, 60, 72, 99, 52, 22, 0),
                OperatorState(6, true, 4, 0, 7, 64, 4, 98, 82, 66, 76, 99, 38, 12, 0)
            ),
            isFactory = true
        )
    )
}
