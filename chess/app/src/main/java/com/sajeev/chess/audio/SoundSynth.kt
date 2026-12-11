package com.sajeev.chess.audio

import com.sajeev.chess.ui.theme.SoundSet
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { MOVE, CAPTURE, CHECK, CASTLE, PROMOTE, START, WIN, LOSE, DRAW, SELECT, ILLEGAL }

/**
 * Synthesises every sound in code (no audio files to license). Each theme has its own palette:
 * crystal bells, soft taps, clicks, stone knocks, synth blips, marble clacks and chiptune.
 */
object SoundSynth {
    const val RATE = 44100

    private enum class Wave { SINE, SQUARE, SAW, TRIANGLE, PULSE25 }

    private class Buf(seconds: Double) {
        val data = FloatArray((seconds * RATE).toInt())

        fun tone(
            freq: Double, at: Double, dur: Double, amp: Double, wave: Wave = Wave.SINE,
            attack: Double = 0.004, tau: Double = dur / 4, endFreq: Double = freq,
        ) {
            val start = (at * RATE).toInt()
            val n = (dur * RATE).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= data.size) break
                val t = i.toDouble() / RATE
                val f = freq + (endFreq - freq) * (i.toDouble() / n)
                phase += f / RATE
                val ph = phase - kotlin.math.floor(phase)
                val v = when (wave) {
                    Wave.SINE -> sin(2 * PI * ph)
                    Wave.SQUARE -> if (ph < 0.5) 1.0 else -1.0
                    Wave.PULSE25 -> if (ph < 0.25) 1.0 else -1.0
                    Wave.SAW -> 2 * ph - 1
                    Wave.TRIANGLE -> 1 - 4 * kotlin.math.abs(ph - 0.5)
                }
                val env = (if (t < attack) t / attack else 1.0) * exp(-(t - attack).coerceAtLeast(0.0) / tau)
                val release = if (i > n - 200) (n - i) / 200.0 else 1.0
                data[idx] += (v * env * amp * release).toFloat()
            }
        }

        /** Inharmonic bell (crystal / glass). */
        fun bell(freq: Double, at: Double, amp: Double, tau: Double = 0.45) {
            val ratios = doubleArrayOf(1.0, 2.0, 2.76, 5.4)
            val amps = doubleArrayOf(1.0, 0.35, 0.28, 0.1)
            for (k in ratios.indices) tone(freq * ratios[k], at, tau * 4, amp * amps[k], attack = 0.002, tau = tau / (1 + k * 0.8))
        }

        /** Band-passed noise burst (knocks, clacks, taps). */
        fun knock(center: Double, q: Double, at: Double, dur: Double, amp: Double, tau: Double, seed: Int = 1) {
            val rnd = Random(seed)
            val w = 2 * PI * center / RATE
            val alpha = sin(w) / (2 * q)
            val b0 = alpha; val b2 = -alpha
            val a0 = 1 + alpha; val a1 = -2 * kotlin.math.cos(w); val a2 = 1 - alpha
            var x1 = 0.0; var x2 = 0.0; var y1 = 0.0; var y2 = 0.0
            val start = (at * RATE).toInt()
            val n = (dur * RATE).toInt()
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= data.size) break
                val t = i.toDouble() / RATE
                val x = (rnd.nextDouble() * 2 - 1) * exp(-t / (tau * 0.25))
                val y = (b0 * x + b2 * x2 - a1 * y1 - a2 * y2) / a0
                x2 = x1; x1 = x; y2 = y1; y1 = y
                data[idx] += (y * amp * 4 * exp(-t / tau)).toFloat()
            }
        }

        /** Gritty 8-bit noise. */
        fun chipNoise(at: Double, dur: Double, amp: Double, rateHz: Double, seed: Int = 3) {
            val rnd = Random(seed)
            val start = (at * RATE).toInt()
            val n = (dur * RATE).toInt()
            val hold = (RATE / rateHz).toInt().coerceAtLeast(1)
            var v = 0.0
            for (i in 0 until n) {
                val idx = start + i
                if (idx >= data.size) break
                if (i % hold == 0) v = if (rnd.nextBoolean()) 1.0 else -1.0
                data[idx] += (v * amp * (1 - i.toDouble() / n)).toFloat()
            }
        }

        fun toPcm(gain: Double): ShortArray {
            var peak = 0f
            for (v in data) peak = maxOf(peak, kotlin.math.abs(v))
            val norm = if (peak > 1f) 1.0 / peak else 1.0
            return ShortArray(data.size) { i -> (data[i] * norm * gain * 32000).toInt().coerceIn(-32767, 32767).toShort() }
        }
    }

    fun generate(set: SoundSet, sfx: Sfx): ShortArray = when (set) {
        SoundSet.CRYSTAL -> crystal(sfx)
        SoundSet.SOFT -> soft(sfx)
        SoundSet.CLICK -> click(sfx)
        SoundSet.STONE -> stone(sfx)
        SoundSet.SYNTH -> synth(sfx)
        SoundSet.MARBLE -> marble(sfx)
        SoundSet.CHIP -> chip(sfx)
    }

    private fun crystal(s: Sfx): ShortArray {
        val b = Buf(if (s == Sfx.WIN || s == Sfx.LOSE || s == Sfx.START || s == Sfx.PROMOTE) 1.6 else 0.9)
        when (s) {
            Sfx.MOVE -> b.bell(1318.5, 0.0, 0.35, 0.3)
            Sfx.CAPTURE -> { b.bell(987.8, 0.0, 0.4, 0.35); b.bell(1480.0, 0.03, 0.3, 0.3); b.knock(6000.0, 2.0, 0.0, 0.08, 0.05, 0.03) }
            Sfx.CHECK -> { b.bell(1760.0, 0.0, 0.35, 0.25); b.bell(1396.9, 0.12, 0.35, 0.3) }
            Sfx.CASTLE -> { b.bell(1174.7, 0.0, 0.3, 0.25); b.bell(1568.0, 0.09, 0.3, 0.3) }
            Sfx.PROMOTE -> listOf(1046.5, 1318.5, 1568.0, 2093.0).forEachIndexed { i, f -> b.bell(f, i * 0.07, 0.28, 0.35) }
            Sfx.START -> { b.bell(523.3, 0.0, 0.25, 0.6); b.bell(659.3, 0.06, 0.22, 0.6); b.bell(784.0, 0.12, 0.22, 0.6) }
            Sfx.WIN -> listOf(784.0, 987.8, 1174.7, 1568.0).forEachIndexed { i, f -> b.bell(f, i * 0.11, 0.3, 0.5) }
            Sfx.LOSE -> listOf(784.0, 622.3, 523.3, 392.0).forEachIndexed { i, f -> b.bell(f, i * 0.16, 0.28, 0.5) }
            Sfx.DRAW -> { b.bell(659.3, 0.0, 0.28, 0.4); b.bell(659.3, 0.2, 0.22, 0.4) }
            Sfx.SELECT -> b.bell(2637.0, 0.0, 0.1, 0.12)
            Sfx.ILLEGAL -> b.tone(220.0, 0.0, 0.18, 0.25, Wave.TRIANGLE, tau = 0.05)
        }
        return b.toPcm(0.8)
    }

    private fun soft(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START, Sfx.PROMOTE)) 1.0 else 0.4)
        fun tap(at: Double, amp: Double, pitch: Double = 190.0) {
            b.knock(1800.0, 1.2, at, 0.05, amp * 0.4, 0.012)
            b.tone(pitch, at, 0.12, amp, tau = 0.03)
        }
        when (s) {
            Sfx.MOVE -> tap(0.0, 0.5)
            Sfx.CAPTURE -> { tap(0.0, 0.6, 170.0); tap(0.045, 0.45, 150.0) }
            Sfx.CHECK -> { b.tone(880.0, 0.0, 0.15, 0.25, tau = 0.06); b.tone(660.0, 0.12, 0.2, 0.25, tau = 0.08) }
            Sfx.CASTLE -> { tap(0.0, 0.5); tap(0.08, 0.45) }
            Sfx.PROMOTE -> listOf(523.3, 659.3, 784.0).forEachIndexed { i, f -> b.tone(f, i * 0.08, 0.3, 0.22, tau = 0.12) }
            Sfx.START -> { b.tone(523.3, 0.0, 0.4, 0.2, tau = 0.15); b.tone(784.0, 0.1, 0.4, 0.2, tau = 0.15) }
            Sfx.WIN -> listOf(523.3, 659.3, 784.0, 1046.5).forEachIndexed { i, f -> b.tone(f, i * 0.1, 0.35, 0.22, tau = 0.15) }
            Sfx.LOSE -> listOf(659.3, 523.3, 440.0).forEachIndexed { i, f -> b.tone(f, i * 0.14, 0.4, 0.22, tau = 0.16) }
            Sfx.DRAW -> { b.tone(587.3, 0.0, 0.3, 0.2, tau = 0.12); b.tone(587.3, 0.18, 0.3, 0.18, tau = 0.12) }
            Sfx.SELECT -> tap(0.0, 0.18, 300.0)
            Sfx.ILLEGAL -> b.tone(160.0, 0.0, 0.15, 0.3, tau = 0.05)
        }
        return b.toPcm(0.85)
    }

    private fun click(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START)) 0.8 else 0.3)
        fun c(at: Double, amp: Double, f: Double = 1200.0) {
            b.knock(3200.0, 3.0, at, 0.03, amp * 0.5, 0.006)
            b.tone(f, at, 0.04, amp * 0.5, tau = 0.008)
        }
        when (s) {
            Sfx.MOVE -> c(0.0, 0.35)
            Sfx.CAPTURE -> { c(0.0, 0.45, 900.0); c(0.035, 0.35, 800.0) }
            Sfx.CHECK -> { c(0.0, 0.35); b.tone(1000.0, 0.04, 0.08, 0.15, tau = 0.03) }
            Sfx.CASTLE -> { c(0.0, 0.35); c(0.07, 0.3) }
            Sfx.PROMOTE -> { c(0.0, 0.3); b.tone(1320.0, 0.04, 0.12, 0.15, tau = 0.05) }
            Sfx.START -> b.tone(880.0, 0.0, 0.2, 0.15, tau = 0.08)
            Sfx.WIN -> { b.tone(880.0, 0.0, 0.2, 0.15, tau = 0.08); b.tone(1320.0, 0.12, 0.3, 0.15, tau = 0.1) }
            Sfx.LOSE -> { b.tone(660.0, 0.0, 0.2, 0.15, tau = 0.08); b.tone(440.0, 0.14, 0.3, 0.15, tau = 0.1) }
            Sfx.DRAW -> b.tone(660.0, 0.0, 0.25, 0.15, tau = 0.1)
            Sfx.SELECT -> c(0.0, 0.12, 1800.0)
            Sfx.ILLEGAL -> b.tone(200.0, 0.0, 0.1, 0.2, tau = 0.03)
        }
        return b.toPcm(0.7)
    }

    private fun stone(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START, Sfx.PROMOTE)) 1.2 else 0.45)
        fun knock(at: Double, amp: Double, seed: Int) {
            b.knock(720.0, 7.0, at, 0.25, amp, 0.05, seed)
            b.knock(1180.0, 9.0, at, 0.2, amp * 0.6, 0.04, seed + 7)
            b.tone(110.0, at, 0.15, amp * 0.8, tau = 0.035)
        }
        when (s) {
            Sfx.MOVE -> knock(0.0, 0.55, 1)
            Sfx.CAPTURE -> { knock(0.0, 0.7, 2); knock(0.06, 0.5, 3) }
            Sfx.CHECK -> { knock(0.0, 0.5, 4); b.tone(392.0, 0.05, 0.35, 0.18, Wave.TRIANGLE, tau = 0.12) }
            Sfx.CASTLE -> { knock(0.0, 0.5, 5); knock(0.11, 0.45, 6) }
            Sfx.PROMOTE -> listOf(392.0, 493.9, 587.3).forEachIndexed { i, f -> b.tone(f, i * 0.09, 0.4, 0.2, Wave.TRIANGLE, tau = 0.15) }
            Sfx.START -> { knock(0.0, 0.4, 7); knock(0.12, 0.4, 8); knock(0.24, 0.5, 9) }
            Sfx.WIN -> listOf(392.0, 493.9, 587.3, 784.0).forEachIndexed { i, f -> b.tone(f, i * 0.12, 0.5, 0.22, Wave.TRIANGLE, tau = 0.2) }
            Sfx.LOSE -> listOf(392.0, 349.2, 311.1, 261.6).forEachIndexed { i, f -> b.tone(f, i * 0.16, 0.5, 0.22, Wave.TRIANGLE, tau = 0.2) }
            Sfx.DRAW -> { knock(0.0, 0.4, 10); knock(0.2, 0.4, 11) }
            Sfx.SELECT -> b.knock(1400.0, 8.0, 0.0, 0.1, 0.18, 0.02, 12)
            Sfx.ILLEGAL -> b.tone(120.0, 0.0, 0.15, 0.4, tau = 0.04)
        }
        return b.toPcm(0.9)
    }

    private fun synth(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START, Sfx.PROMOTE)) 1.0 else 0.4)
        when (s) {
            Sfx.MOVE -> b.tone(660.0, 0.0, 0.07, 0.22, Wave.SQUARE, tau = 0.04, endFreq = 990.0)
            Sfx.CAPTURE -> { b.tone(880.0, 0.0, 0.16, 0.25, Wave.SAW, tau = 0.07, endFreq = 220.0); b.knock(4000.0, 1.0, 0.0, 0.08, 0.08, 0.03) }
            Sfx.CHECK -> { b.tone(1320.0, 0.0, 0.07, 0.2, Wave.SQUARE, tau = 0.05); b.tone(990.0, 0.09, 0.07, 0.2, Wave.SQUARE, tau = 0.05); b.tone(1320.0, 0.18, 0.09, 0.2, Wave.SQUARE, tau = 0.06) }
            Sfx.CASTLE -> { b.tone(660.0, 0.0, 0.06, 0.2, Wave.SQUARE, tau = 0.04, endFreq = 880.0); b.tone(880.0, 0.08, 0.06, 0.2, Wave.SQUARE, tau = 0.04, endFreq = 1175.0) }
            Sfx.PROMOTE -> listOf(523.3, 659.3, 784.0, 1046.5, 1318.5).forEachIndexed { i, f -> b.tone(f, i * 0.05, 0.12, 0.18, Wave.SAW, tau = 0.08) }
            Sfx.START -> b.tone(220.0, 0.0, 0.5, 0.2, Wave.SAW, tau = 0.3, endFreq = 880.0)
            Sfx.WIN -> listOf(659.3, 784.0, 987.8, 1318.5).forEachIndexed { i, f -> b.tone(f, i * 0.09, 0.2, 0.2, Wave.SQUARE, tau = 0.12) }
            Sfx.LOSE -> b.tone(880.0, 0.0, 0.7, 0.2, Wave.SAW, tau = 0.4, endFreq = 110.0)
            Sfx.DRAW -> { b.tone(587.3, 0.0, 0.15, 0.18, Wave.SQUARE, tau = 0.1); b.tone(587.3, 0.18, 0.15, 0.18, Wave.SQUARE, tau = 0.1) }
            Sfx.SELECT -> b.tone(1760.0, 0.0, 0.03, 0.1, Wave.SQUARE, tau = 0.015)
            Sfx.ILLEGAL -> b.tone(180.0, 0.0, 0.12, 0.25, Wave.SAW, tau = 0.05, endFreq = 120.0)
        }
        return b.toPcm(0.75)
    }

    private fun marble(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START, Sfx.PROMOTE)) 1.4 else 0.5)
        fun clack(at: Double, amp: Double, seed: Int) {
            b.knock(2200.0, 14.0, at, 0.3, amp, 0.06, seed)
            b.knock(3400.0, 16.0, at, 0.25, amp * 0.6, 0.05, seed + 3)
            b.tone(160.0, at, 0.18, amp * 0.9, tau = 0.05)
        }
        when (s) {
            Sfx.MOVE -> clack(0.0, 0.5, 1)
            Sfx.CAPTURE -> { clack(0.0, 0.65, 2); clack(0.05, 0.5, 3) }
            Sfx.CHECK -> { clack(0.0, 0.45, 4); b.tone(523.3, 0.05, 0.6, 0.2, tau = 0.2); b.tone(1046.5, 0.05, 0.6, 0.06, tau = 0.15) }
            Sfx.CASTLE -> { clack(0.0, 0.5, 5); clack(0.12, 0.45, 6) }
            Sfx.PROMOTE -> listOf(523.3, 659.3, 784.0, 1046.5).forEachIndexed { i, f -> b.tone(f, i * 0.1, 0.6, 0.18, tau = 0.25); b.tone(f * 2, i * 0.1, 0.4, 0.05, tau = 0.15) }
            Sfx.START -> listOf(392.0, 523.3, 659.3).forEach { f -> b.tone(f, 0.0, 1.0, 0.16, tau = 0.4) }
            Sfx.WIN -> listOf(523.3, 659.3, 784.0, 1046.5).forEachIndexed { i, f -> b.tone(f, i * 0.13, 0.8, 0.18, tau = 0.3); b.tone(f * 2, i * 0.13, 0.5, 0.05, tau = 0.2) }
            Sfx.LOSE -> listOf(523.3, 466.2, 392.0, 311.1).forEachIndexed { i, f -> b.tone(f, i * 0.18, 0.8, 0.18, tau = 0.3) }
            Sfx.DRAW -> { b.tone(523.3, 0.0, 0.6, 0.18, tau = 0.25); b.tone(523.3, 0.22, 0.6, 0.16, tau = 0.25) }
            Sfx.SELECT -> b.knock(3000.0, 15.0, 0.0, 0.12, 0.2, 0.03, 9)
            Sfx.ILLEGAL -> b.tone(140.0, 0.0, 0.15, 0.4, tau = 0.04)
        }
        return b.toPcm(0.9)
    }

    private fun chip(s: Sfx): ShortArray {
        val b = Buf(if (s in setOf(Sfx.WIN, Sfx.LOSE, Sfx.START, Sfx.PROMOTE)) 1.1 else 0.4)
        val w = Wave.PULSE25
        fun note(f: Double, at: Double, d: Double, amp: Double = 0.16) = b.tone(f, at, d, amp, w, attack = 0.001, tau = 10.0)
        when (s) {
            Sfx.MOVE -> { note(523.3, 0.0, 0.04); note(784.0, 0.04, 0.04) }
            Sfx.CAPTURE -> { b.chipNoise(0.0, 0.09, 0.18, 6000.0); note(392.0, 0.02, 0.05); note(262.0, 0.07, 0.06) }
            Sfx.CHECK -> listOf(988.0, 740.0, 988.0, 740.0).forEachIndexed { i, f -> note(f, i * 0.06, 0.05) }
            Sfx.CASTLE -> { note(523.3, 0.0, 0.04); note(659.3, 0.05, 0.04); note(784.0, 0.1, 0.05) }
            Sfx.PROMOTE -> listOf(523.3, 659.3, 784.0, 1046.5, 1318.5, 1568.0).forEachIndexed { i, f -> note(f, i * 0.045, 0.045) }
            Sfx.START -> listOf(392.0, 523.3, 659.3, 784.0, 659.3, 784.0).forEachIndexed { i, f -> note(f, i * 0.09, 0.08) }
            Sfx.WIN -> listOf(523.3, 659.3, 784.0, 1046.5, 784.0, 1046.5).forEachIndexed { i, f -> note(f, i * 0.1, if (i == 5) 0.3 else 0.09) }
            Sfx.LOSE -> listOf(392.0, 370.0, 349.2, 329.6).forEachIndexed { i, f -> note(f, i * 0.18, 0.16) }
            Sfx.DRAW -> { note(440.0, 0.0, 0.1); note(440.0, 0.15, 0.1) }
            Sfx.SELECT -> note(1046.5, 0.0, 0.02, 0.08)
            Sfx.ILLEGAL -> { b.chipNoise(0.0, 0.06, 0.12, 1500.0); note(130.8, 0.0, 0.08) }
        }
        return b.toPcm(0.75)
    }

    /** Wraps 16-bit mono PCM in a WAV header. */
    fun wav(pcm: ShortArray): ByteArray {
        val dataLen = pcm.size * 2
        val out = java.nio.ByteBuffer.allocate(44 + dataLen).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        out.put("RIFF".toByteArray()); out.putInt(36 + dataLen); out.put("WAVE".toByteArray())
        out.put("fmt ".toByteArray()); out.putInt(16); out.putShort(1); out.putShort(1)
        out.putInt(RATE); out.putInt(RATE * 2); out.putShort(2); out.putShort(16)
        out.put("data".toByteArray()); out.putInt(dataLen)
        for (v in pcm) out.putShort(v)
        return out.array()
    }
}
