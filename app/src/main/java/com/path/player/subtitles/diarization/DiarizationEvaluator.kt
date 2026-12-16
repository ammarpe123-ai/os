package com.path.player.subtitles.diarization

/**
 * Segment-level diarization scoring.
 *
 * Because speaker ids are arbitrary, accuracy is measured after the best one-to-one relabeling of
 * predicted ids onto reference ids (brute force for small speaker counts, greedy otherwise). An
 * "unknown" prediction is always counted as an error so honesty is not rewarded.
 */
object DiarizationEvaluator {

    data class Score(
        val accuracy: Double,
        val referenceSpeakers: Int,
        val predictedSpeakers: Int
    ) {
        val speakerCountError: Int get() = kotlin.math.abs(referenceSpeakers - predictedSpeakers)
    }

    fun score(reference: List<Int>, predicted: List<Int>): Score {
        require(reference.size == predicted.size) { "Reference and predicted labels must align." }
        if (reference.isEmpty()) return Score(1.0, 0, 0)
        val referenceSpeakers = reference.filter { it >= 0 }.toSet()
        val predictedSpeakers = predicted.filter { it >= 0 }.toSet()

        val accuracy = if (predictedSpeakers.size <= MAX_EXACT && referenceSpeakers.size <= MAX_EXACT) {
            bestExactAccuracy(reference, predicted, predictedSpeakers.toList(), referenceSpeakers.toList())
        } else {
            greedyAccuracy(reference, predicted, predictedSpeakers.toList(), referenceSpeakers.toList())
        }
        return Score(accuracy, referenceSpeakers.size, predictedSpeakers.size)
    }

    private fun bestExactAccuracy(
        reference: List<Int>,
        predicted: List<Int>,
        predictedLabels: List<Int>,
        referenceLabels: List<Int>
    ): Double {
        var best = -1
        for (permutation in permutations(referenceLabels, predictedLabels.size)) {
            val mapping = predictedLabels.sorted().zip(permutation).toMap()
            val matches = predicted.indices.count { index ->
                val mapped = mapping[predicted[index]] ?: Int.MIN_VALUE
                mapped == reference[index]
            }
            if (matches > best) best = matches
        }
        return if (best < 0) 0.0 else best.toDouble() / reference.size
    }

    private fun greedyAccuracy(
        reference: List<Int>,
        predicted: List<Int>,
        predictedLabels: List<Int>,
        referenceLabels: List<Int>
    ): Double {
        val remaining = referenceLabels.toMutableList()
        val mapping = HashMap<Int, Int>()
        predictedLabels.sorted().forEach { label ->
            val best = remaining.maxByOrNull { candidate ->
                predicted.indices.count { index -> predicted[index] == label && reference[index] == candidate }
            }
            if (best != null) {
                mapping[label] = best
                remaining.remove(best)
            }
        }
        val matches = predicted.indices.count { index ->
            mapping[predicted[index]] == reference[index]
        }
        return matches.toDouble() / reference.size
    }

    private fun permutations(labels: List<Int>, size: Int): Sequence<List<Int>> {
        if (size == 0) return sequenceOf(emptyList())
        if (size > labels.size) return sequenceOf(labels.take(size))
        val results = ArrayList<List<Int>>()
        fun backtrack(prefix: MutableList<Int>, remaining: List<Int>) {
            if (prefix.size == size) {
                results += prefix.toList()
                return
            }
            remaining.forEachIndexed { index, value ->
                prefix += value
                backtrack(prefix, remaining.filterIndexed { position, _ -> position != index })
                prefix.removeAt(prefix.size - 1)
            }
        }
        backtrack(mutableListOf(), labels)
        return results.asSequence()
    }

    private const val MAX_EXACT = 6
}
