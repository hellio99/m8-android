package com.example.synth

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import com.example.model.Dx7Algorithms
import com.example.model.FmAlgorithmSpec
import com.example.model.FmPatch
import com.example.model.OperatorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Real-time 8-voice polyphonic 6-operator FM synthesizer audio engine.
 *
 * Faithfully renders all 32 Yamaha DX7 / M-VAVE FM-1 algorithms with self-feedback,
 * 4-stage operator envelopes, pitch bend, mod wheel vibrato, and live macro overrides
 * from the SMK-37 knobs/faders or Dirtywave M8 CC lanes.
 */
class Fm6OpAudioEngine {

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val BUFFER_FRAMES = 512
        private const val MAX_VOICES = 8
        private const val TWO_PI = (2.0 * PI).toFloat()
        private const val SCOPE_SIZE = 64
    }

    private class Voice {
        var active = false
        var released = false
        var midiNote = 60
        var velocity = 0.8f
        var baseFreq = 261.63f
        var age = 0L
        var patch: FmPatch = FmPatch()
        var algo: FmAlgorithmSpec = Dx7Algorithms.get(5)
        val phases = FloatArray(6)
        val prevOutputs = FloatArray(6)
        val envLevels = FloatArray(6)
        val envStages = IntArray(6) // 0=A, 1=D1, 2=D2, 3=Sustain, 4=Release, 5=Done
        var feedbackPrev1 = 0f
        var feedbackPrev2 = 0f
    }

    private val voices = Array(MAX_VOICES) { Voice() }
    private val voiceLock = Any()
    private var voiceAgeCounter = 0L

    @Volatile private var activePatch: FmPatch = FmPatch()
    @Volatile private var pitchBendSemitones: Float = 0f
    @Volatile private var modWheelDepth: Float = 0f
    @Volatile private var macroModIndexScale: Float = 1f
    @Volatile private var macroFeedbackOffset: Int = 0
    @Volatile private var macroReleaseScale: Float = 1f
    @Volatile private var macroDetuneSpread: Float = 0f
    @Volatile private var masterGain: Float = 0.78f
    @Volatile private var audioMuted: Boolean = false

    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null
    private var lfoPhase = 0f

    private val _scopeSamples = MutableStateFlow(FloatArray(SCOPE_SIZE))
    val scopeSamples: StateFlow<FloatArray> = _scopeSamples.asStateFlow()

    private val _peakLevel = MutableStateFlow(0f)
    val peakLevel: StateFlow<Float> = _peakLevel.asStateFlow()

    fun setActivePatch(patch: FmPatch) {
        activePatch = patch
        synchronized(voiceLock) {
            val algo = Dx7Algorithms.get(patch.algorithm)
            for (v in voices) {
                if (v.active && v.patch.id == patch.id) {
                    v.patch = patch
                    v.algo = algo
                }
            }
        }
    }

    fun setPitchBend(normalizedMinusOneToOne: Float) {
        pitchBendSemitones = normalizedMinusOneToOne.coerceIn(-1f, 1f) * 2f
    }

    fun setModWheel(normalizedZeroToOne: Float) {
        modWheelDepth = normalizedZeroToOne.coerceIn(0f, 1f)
    }

    fun setMacroModIndex(normalized: Float) {
        macroModIndexScale = 0.2f + normalized.coerceIn(0f, 1f) * 2.2f
    }

    fun setMacroFeedbackOffset(offset: Int) {
        macroFeedbackOffset = offset.coerceIn(-7, 7)
    }

    fun setMacroReleaseScale(normalized: Float) {
        macroReleaseScale = 0.25f + normalized.coerceIn(0f, 1f) * 2.5f
    }

    fun setMacroDetuneSpread(normalized: Float) {
        macroDetuneSpread = normalized.coerceIn(0f, 1f) * 18f
    }

    fun setMasterGain(normalized: Float) {
        masterGain = normalized.coerceIn(0f, 1f) * 0.9f
    }

    fun setMuted(muted: Boolean) {
        audioMuted = muted
    }

    fun start() {
        if (running.getAndSet(true)) return
        val thread = Thread({ renderLoop() }, "FM8-AudioEngine")
        thread.priority = Thread.MAX_PRIORITY
        audioThread = thread
        thread.start()
    }

    fun stop() {
        running.set(false)
        try {
            audioThread?.join(250)
        } catch (_: InterruptedException) {
        }
        audioThread = null
        releaseTrack()
    }

    fun noteOn(midiNote: Int, velocity: Int = 100, patchOverride: FmPatch? = null) {
        if (!running.get()) start()
        val chosenPatch = patchOverride ?: activePatch
        val chosenAlgo = Dx7Algorithms.get(chosenPatch.algorithm)
        val clampedNote = midiNote.coerceIn(12, 115)
        val freq = 440f * 2.0.pow((clampedNote - 69) / 12.0).toFloat()
        val velNorm = (velocity.coerceIn(1, 127) / 127f)

        synchronized(voiceLock) {
            // Reuse same note or steal oldest voice
            val target = voices.firstOrNull { !it.active }
                ?: voices.firstOrNull { it.released }
                ?: voices.minBy { it.age }

            target.active = true
            target.released = false
            target.midiNote = clampedNote
            target.velocity = velNorm
            target.baseFreq = freq
            target.age = ++voiceAgeCounter
            target.patch = chosenPatch
            target.algo = chosenAlgo
            target.feedbackPrev1 = 0f
            target.feedbackPrev2 = 0f
            for (i in 0 until 6) {
                target.phases[i] = 0f
                target.prevOutputs[i] = 0f
                target.envLevels[i] = 0f
                target.envStages[i] = 0
            }
        }
    }

    fun noteOff(midiNote: Int) {
        synchronized(voiceLock) {
            for (v in voices) {
                if (v.active && v.midiNote == midiNote && !v.released) {
                    v.released = true
                    for (i in 0 until 6) {
                        if (v.envStages[i] < 4) v.envStages[i] = 4
                    }
                }
            }
        }
    }

    fun panicAllNotesOff() {
        synchronized(voiceLock) {
            for (v in voices) {
                v.active = false
                v.released = true
                for (i in 0 until 6) {
                    v.envLevels[i] = 0f
                    v.envStages[i] = 5
                }
            }
        }
        _scopeSamples.value = FloatArray(SCOPE_SIZE)
        _peakLevel.value = 0f
    }

    private fun initTrack(): AudioTrack? {
        return try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(BUFFER_FRAMES * 2)

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()

            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val builder = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }
            val track = builder.build()
            track.play()
            track
        } catch (_: Throwable) {
            null
        }
    }

    private fun releaseTrack() {
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {
        }
        audioTrack = null
    }

    private fun renderLoop() {
        val pcm = ShortArray(BUFFER_FRAMES)
        val scopeTmp = FloatArray(SCOPE_SIZE)
        var track = initTrack()
        audioTrack = track
        var frameCounter = 0

        while (running.get()) {
            var peak = 0f
            val pitchMult = 2.0.pow(pitchBendSemitones / 12.0).toFloat()
            val lfoFreq = 0.5f + (activePatch.lfoSpeed / 99f) * 8.5f
            val lfoStep = TWO_PI * lfoFreq / SAMPLE_RATE
            val vibDepth = ((activePatch.lfoDepth / 99f) * 0.015f) + (modWheelDepth * 0.035f)

            for (s in 0 until BUFFER_FRAMES) {
                lfoPhase += lfoStep
                if (lfoPhase > TWO_PI) lfoPhase -= TWO_PI
                val vibrato = 1f + sin(lfoPhase.toDouble()).toFloat() * vibDepth
                var mix = 0f

                if (!audioMuted) {
                    synchronized(voiceLock) {
                        for (v in voices) {
                            if (!v.active) continue
                            mix += renderVoiceSample(v, pitchMult * vibrato)
                        }
                    }
                }

                val shaped = tanh((mix * masterGain * 0.42f).toDouble()).toFloat()
                val absVal = kotlin.math.abs(shaped)
                if (absVal > peak) peak = absVal
                pcm[s] = (shaped * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                if (s % (BUFFER_FRAMES / SCOPE_SIZE) == 0) {
                    val idx = s / (BUFFER_FRAMES / SCOPE_SIZE)
                    if (idx < SCOPE_SIZE) scopeTmp[idx] = shaped
                }
            }

            if (track != null) {
                val written = track.write(pcm, 0, pcm.size)
                if (written < 0) {
                    releaseTrack()
                    track = initTrack()
                    audioTrack = track
                }
            } else {
                // Graceful fallback if audio hardware isn't available in headless container
                try {
                    Thread.sleep(11)
                } catch (_: InterruptedException) {
                    break
                }
            }

            frameCounter++
            if (frameCounter % 2 == 0) {
                _scopeSamples.value = scopeTmp.copyOf()
                _peakLevel.value = peak
            }
        }
        releaseTrack()
    }

    private fun renderVoiceSample(v: Voice, pitchFactor: Float): Float {
        val ops = v.patch.operators
        val algo = v.algo
        val opOutputs = FloatArray(6)
        val fbLevel = (v.patch.feedback + macroFeedbackOffset).coerceIn(0, 7)
        val fbGain = if (fbLevel == 0) 0f else (2.0.pow((fbLevel - 7).toDouble()).toFloat() * 3.4f)

        // Evaluate operators in reverse order (OP6 -> OP1) so modulators compute before carriers
        var anyCarrierAlive = false
        for (opIdx in 5 downTo 0) {
            val opNum = opIdx + 1
            val op = ops.getOrNull(opIdx) ?: OperatorState(opNum)
            val env = advanceEnvelope(v, opIdx, op)
            val isCarrier = opNum in algo.carriers
            if (isCarrier && env > 0.0008f) anyCarrierAlive = true

            if (!op.enabled || op.outputLevel == 0 || env <= 0.0001f) {
                opOutputs[opIdx] = 0f
                v.prevOutputs[opIdx] = 0f
                continue
            }

            // Sum phase modulation inputs from algorithm routing
            var modSum = 0f
            val sources = algo.modulations[opNum]
            if (sources != null) {
                for (srcOp in sources) {
                    modSum += opOutputs[srcOp - 1]
                }
            }
            if (opNum == algo.feedbackOp && fbGain > 0f) {
                modSum += ((v.feedbackPrev1 + v.feedbackPrev2) * 0.5f) * fbGain
            }

            val spreadDetune = 1f + ((opIdx - 2.5f) * macroDetuneSpread * 0.00025f)
            val opFreq = (v.baseFreq * op.frequencyRatio() * pitchFactor * spreadDetune).coerceIn(18f, 16000f)
            v.phases[opIdx] += (TWO_PI * opFreq) / SAMPLE_RATE
            if (v.phases[opIdx] > TWO_PI) v.phases[opIdx] -= TWO_PI

            val velCurve = 1f - (op.velocitySens / 7f) * (1f - v.velocity)
            val levelCurve = (op.outputLevel / 99f).pow(1.65f)
            val modBoost = if (isCarrier) 1f else 4.2f * macroModIndexScale
            val rawSine = sin((v.phases[opIdx] + modSum).toDouble()).toFloat()
            val outVal = rawSine * env * levelCurve * velCurve * modBoost

            if (opNum == algo.feedbackOp) {
                v.feedbackPrev2 = v.feedbackPrev1
                v.feedbackPrev1 = rawSine * env * levelCurve
            }
            opOutputs[opIdx] = outVal
            v.prevOutputs[opIdx] = outVal
        }

        if (!anyCarrierAlive && v.released) {
            v.active = false
            return 0f
        }

        var carrierMix = 0f
        val carriers = algo.carriers
        for (c in carriers) {
            carrierMix += opOutputs[c - 1]
        }
        return carrierMix / carriers.size.coerceAtLeast(1)
    }

    private fun advanceEnvelope(v: Voice, idx: Int, op: OperatorState): Float {
        var level = v.envLevels[idx]
        val stage = v.envStages[idx]
        val l1 = (op.l1 / 99f).coerceIn(0f, 1f)
        val l2 = (op.l2 / 99f).coerceIn(0f, 1f)
        val l3 = (op.l3 / 99f).coerceIn(0f, 1f)

        when (stage) {
            0 -> { // Attack to L1
                val step = rateToStep(op.r1, isAttack = true)
                level += step
                if (level >= l1) {
                    level = l1
                    v.envStages[idx] = 1
                }
            }
            1 -> { // Decay 1 to L2
                val step = rateToStep(op.r2, isAttack = false)
                level = moveToward(level, l2, step)
                if (kotlin.math.abs(level - l2) < 0.001f) {
                    level = l2
                    v.envStages[idx] = 2
                }
            }
            2 -> { // Decay 2 to L3 (sustain)
                val step = rateToStep(op.r3, isAttack = false)
                level = moveToward(level, l3, step)
                if (kotlin.math.abs(level - l3) < 0.001f) {
                    level = l3
                    v.envStages[idx] = 3
                }
            }
            3 -> { // Sustain hold
                if (v.released) v.envStages[idx] = 4
            }
            4 -> { // Release to 0
                val step = (rateToStep(op.r4, isAttack = false) / macroReleaseScale).coerceAtLeast(0.00001f)
                level -= step
                if (level <= 0.0005f) {
                    level = 0f
                    v.envStages[idx] = 5
                }
            }
            else -> {
                level = 0f
            }
        }
        v.envLevels[idx] = level
        return level
    }

    private fun rateToStep(rate: Int, isAttack: Boolean): Float {
        val r = rate.coerceIn(0, 99) / 99f
        val seconds = if (isAttack) {
            0.002f + (1f - r).pow(3.2f) * 2.8f
        } else {
            0.025f + (1f - r).pow(2.8f) * 5.2f
        }
        return 1f / (seconds * SAMPLE_RATE)
    }

    private fun moveToward(current: Float, target: Float, step: Float): Float {
        return when {
            current < target -> (current + step).coerceAtMost(target)
            current > target -> (current - step).coerceAtLeast(target)
            else -> target
        }
    }
}
