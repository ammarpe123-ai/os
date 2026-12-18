package com.path.player.subtitles.diarization

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Mel-frequency cepstral coefficients computed from raw mono PCM.
 *
 * This is a genuine acoustic front-end: pre-emphasis, a Hamming window, an FFT power spectrum, a
 * triangular mel filterbank, a log, and a DCT-II. It is the feature stage a speaker-identity
 * pipeline needs; it is not a pause heuristic. Pure Kotlin, so frames and coefficients are
 * unit tested on the JVM.
 */
class MfccExtractor(
    val sampleRateHz: Int = DEFAULT_SAMPLE_RATE,
    val frameSize: Int = DEFAULT_FRAME_SIZE,
    val hopSize: Int = DEFAULT_HOP_SIZE,
    val melFilters: Int = DEFAULT_MEL_FILTERS,
    val cepstra: Int = DEFAULT_CEPSTRA
) {
    init {
        require(sampleRateHz in 8_000..48_000) { "Sample rate is outside the supported range." }
        require(frameSize in 256..2_048 && frameSize and (frameSize - 1) == 0) {
            "Frame size must be a power of two between 256 and 2048."
        }
        require(hopSize in 1..frameSize) { "Hop size must be between 1 and the frame size." }
        require(melFilters in 16..64) { "Mel filter count is outside the supported range." }
        require(cepstra in 8..24) { "Cepstra count is outside the supported range." }
    }

    private val filterBank: Array<FloatArray> = buildFilterBank()
    private val dctMatrix: Array<FloatArray> = buildDctMatrix()

    /** Returns one MFCC vector per hop-aligned frame; empty when the clip is shorter than a frame. */
    fun compute(samples: FloatArray): Array<FloatArray> {
        if (samples.size < frameSize) return emptyArray()
        val frameCount = (samples.size - frameSize) / hopSize + 1
        val output = ArrayList<FloatArray>(frameCount)
        val windowed = DoubleArray(frameSize)
        val re = DoubleArray(frameSize)
        val im = DoubleArray(frameSize)
        val power = DoubleArray(frameSize / 2 + 1)
        val hamming = DoubleArray(frameSize) { 0.54 - 0.46 * cos(2.0 * PI * it / (frameSize - 1)) }
        for (frame in 0 until frameCount) {
            val start = frame * hopSize
            for (index in 0 until frameSize) {
                val current = samples[start + index].toDouble()
                val previous = if (start + index - 1 >= 0) samples[start + index - 1].toDouble() else 0.0
                windowed[index] = (current - 0.97 * previous) * hamming[index]
                re[index] = windowed[index]
                im[index] = 0.0
            }
            fft(re, im)
            for (bin in power.indices) {
                power[bin] = (re[bin] * re[bin] + im[bin] * im[bin]) / frameSize
            }
            val logEnergies = DoubleArray(melFilters) { filter ->
                var energy = 0.0
                val weights = filterBank[filter]
                for (bin in weights.indices) energy += weights[bin] * power[bin]
                ln(energy + 1e-10)
            }
            val coefficients = FloatArray(cepstra)
            for (coefficient in 0 until cepstra) {
                var sum = 0.0
                val basis = dctMatrix[coefficient]
                for (index in 0 until melFilters) sum += logEnergies[index] * basis[index]
                coefficients[coefficient] = sum.toFloat()
            }
            output += coefficients
        }
        return output.toTypedArray()
    }

    private fun buildFilterBank(): Array<FloatArray> {
        val bins = frameSize / 2 + 1
        val lowMel = hzToMel(20.0)
        val highMel = hzToMel(sampleRateHz / 2.0)
        val points = DoubleArray(melFilters + 2) { index ->
            melToHz(lowMel + (highMel - lowMel) * index / (melFilters + 1))
        }
        val binOf = { hz: Double -> ((frameSize + 1) * hz / sampleRateHz).toInt().coerceIn(0, bins - 1) }
        return Array(melFilters) { filter ->
            val weights = FloatArray(bins)
            val left = binOf(points[filter])
            val center = binOf(points[filter + 1])
            val right = binOf(points[filter + 2])
            for (bin in left until center) {
                if (center != left) weights[bin] = ((bin - left).toFloat() / (center - left))
            }
            for (bin in center until right) {
                if (right != center) weights[bin] = ((right - bin).toFloat() / (right - center))
            }
            weights
        }
    }

    private fun buildDctMatrix(): Array<FloatArray> = Array(cepstra) { coefficient ->
        FloatArray(melFilters) { index ->
            (cos(PI * coefficient * (index + 0.5) / melFilters)).toFloat()
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 16_000
        const val DEFAULT_FRAME_SIZE = 512
        const val DEFAULT_HOP_SIZE = 160
        const val DEFAULT_MEL_FILTERS = 26
        const val DEFAULT_CEPSTRA = 13

        fun hzToMel(hz: Double): Double = 2595.0 * log10(1.0 + hz / 700.0)
        fun melToHz(mel: Double): Double = 700.0 * (10.0.pow(mel / 2595.0) - 1.0)

        /** In-place iterative radix-2 Cooley-Tukey FFT; the length must be a power of two. */
        fun fft(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            require(n and (n - 1) == 0) { "FFT length must be a power of two." }
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j or bit
                if (i < j) {
                    val tr = re[i]; re[i] = re[j]; re[j] = tr
                    val ti = im[i]; im[i] = im[j]; im[j] = ti
                }
            }
            var length = 2
            while (length <= n) {
                val angle = -2.0 * PI / length
                val wRe = cos(angle)
                val wIm = sin(angle)
                var i = 0
                while (i < n) {
                    var curRe = 1.0
                    var curIm = 0.0
                    val half = length / 2
                    for (k in 0 until half) {
                        val uRe = re[i + k]
                        val uIm = im[i + k]
                        val vRe = re[i + k + half] * curRe - im[i + k + half] * curIm
                        val vIm = re[i + k + half] * curIm + im[i + k + half] * curRe
                        re[i + k] = uRe + vRe
                        im[i + k] = uIm + vIm
                        re[i + k + half] = uRe - vRe
                        im[i + k + half] = uIm - vIm
                        val nextRe = curRe * wRe - curIm * wIm
                        curIm = curRe * wIm + curIm * wRe
                        curRe = nextRe
                    }
                    i += length
                }
                length = length shl 1
            }
        }

        fun magnitude(re: DoubleArray, im: DoubleArray): DoubleArray =
            DoubleArray(re.size) { sqrt(re[it] * re[it] + im[it] * im[it]) }
    }
}
