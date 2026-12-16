package com.path.player.studio.embedding

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import java.io.Closeable
import java.io.File
import java.io.IOException

/**
 * Real sentence-embedding inference through ONNX Runtime Mobile (MIT).
 *
 * The user installs a BERT-family ONNX encoder plus its `vocab.txt` through the model center; this
 * engine tokenizes with [WordPieceTokenizer], runs the model, mean-pools the last hidden state with
 * the attention mask, and L2-normalizes the result. It never falls back to lexical scoring: when no
 * model is installed, the caller must use the labelled BM25 path instead.
 *
 * The runtime is real and compiles into the APK; inference itself needs a model file and a device,
 * so device accuracy is QA-pending while tokenizer, pooling and index behaviour are JVM-tested.
 */
class OnnxEmbeddingEngine(
    private val modelFile: File,
    vocabFile: File,
    private val maxLength: Int = WordPieceTokenizer.DEFAULT_MAX_LENGTH,
    intraOpThreads: Int = 2
) : Closeable {

    private data class InputBinding(
        val ids: String,
        val mask: String?,
        val tokenTypes: String?,
        val positionIds: String?
    )

    private val tokenizer: WordPieceTokenizer
    private val environment: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val sessionOptions: OrtSession.SessionOptions
    private val session: OrtSession
    private val inputBinding: InputBinding
    private val outputName: String
    private val outputIndex: Int
    private val outputRank: Int

    val dimensions: Int

    init {
        if (!modelFile.isFile) throw IOException("فایل مدل embedding نصب نشده است.")
        if (!vocabFile.isFile) throw IOException("فایل واژگان مدل embedding نصب نشده است.")
        tokenizer = WordPieceTokenizer(
            WordPieceTokenizer.vocabularyFromLines(vocabFile.readLines()),
            maxLength
        )
        try {
            sessionOptions = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(intraOpThreads.coerceIn(1, 8))
            }
            session = environment.createSession(modelFile.absolutePath, sessionOptions)
        } catch (error: OrtException) {
            throw IOException("مدل embedding بارگذاری نشد: ${error.message}", error)
        }
        inputBinding = resolveInputBinding()
        val outputNames = session.outputNames.toList()
        if (outputNames.isEmpty()) throw IOException("مدل embedding هیچ خروجی ندارد.")
        outputName = OUTPUT_PREFERENCE.firstOrNull { it in outputNames } ?: outputNames.first()
        outputIndex = outputNames.indexOf(outputName)
        outputRank = runCatching {
            (session.getOutputInfo()[outputName]?.info as? TensorInfo)?.shape?.size ?: 3
        }.getOrDefault(3)
        dimensions = runCatching { resolveDimensions() }.getOrElse { error ->
            close()
            throw IOException("ابعاد خروجی مدل embedding قابل تعیین نیست: ${error.message}", error)
        }
    }

    fun embed(text: String): FloatArray {
        val encoded = tokenizer.encode(text)
        return runModel(encoded)
    }

    private fun runModel(encoded: WordPieceTokenizer.Encoded): FloatArray {
        val tensors = mutableListOf<OnnxTensor>()
        try {
            val inputs = HashMap<String, OnnxTensor>(3)
            fun bind(name: String?, data: LongArray) {
                if (name == null) return
                val tensor = OnnxTensor.createTensor(environment, arrayOf(data))
                tensors += tensor
                inputs[name] = tensor
            }
            bind(inputBinding.ids, encoded.inputIds)
            bind(inputBinding.mask, encoded.attentionMask)
            bind(inputBinding.tokenTypes, encoded.tokenTypeIds)
            bind(
                inputBinding.positionIds,
                LongArray(encoded.inputIds.size) { it.toLong() }
            )
            session.run(inputs).use { result ->
                val tensor = result.get(outputIndex) as? OnnxTensor
                    ?: throw IOException("خروجی مدل embedding نامعتبر است.")
                val buffer = tensor.floatBuffer
                val floats = FloatArray(buffer.remaining())
                buffer.get(floats)
                // Read the concrete tensor rank: some exports have dynamic or
                // differently-ranked outputs than the session metadata suggested.
                val actualRank = (tensor.info as? TensorInfo)?.shape?.size ?: outputRank
                return when (actualRank) {
                    0, 1, 2 -> VectorMath.l2Normalize(floats)
                    else -> {
                        val sequence = encoded.inputIds.size
                        if (floats.size % sequence != 0) {
                            throw IOException("شکل خروجی مدل embedding غیرمنتظره است.")
                        }
                        val hidden = floats.size / sequence
                        val tokenVectors = Array(sequence) { index ->
                            FloatArray(hidden) { dimension ->
                                floats[index * hidden + dimension]
                            }
                        }
                        val pooled = VectorMath.meanPool(tokenVectors, encoded.attentionMask)
                        VectorMath.l2Normalize(pooled)
                    }
                }
            }
        } catch (error: OrtException) {
            throw IOException("استنتاج embedding ناموفق بود: ${error.message}", error)
        } finally {
            tensors.forEach { runCatching { it.close() } }
        }
    }

    private fun resolveDimensions(): Int {
        // A single probe run gives the true hidden size even when the model shape is dynamic.
        val encoded = tokenizer.encode("probe")
        val total = runModel(encoded).size
        return total
    }

    /**
     * Maps the model's real input names instead of assuming one export's spelling. BERT-family
     * exports use several conventions (`input_ids`, `input.1`, `input_ids:0`, …), and some omit
     * `token_type_ids` entirely; sending an unknown input makes ONNX Runtime reject the run.
     */
    private fun resolveInputBinding(): InputBinding {
        val names = session.inputNames
        fun find(vararg candidates: String): String? = candidates.firstOrNull { it in names }
        val ids = find("input_ids", "input.1", "input_ids:0", "ids", "tokens")
            ?: throw IOException(
                "ورودی input_ids در مدل embedding پیدا نشد؛ ورودی‌های مدل: ${names.joinToString()}"
            )
        val mask = find("attention_mask", "input_mask", "attention_mask:0", "mask", "input.2")
        val tokenTypes = find("token_type_ids", "segment_ids", "token_type_ids:0", "input.3")
        val positionIds = find("position_ids", "position_ids:0")
        val known = setOfNotNull(ids, mask, tokenTypes, positionIds)
        val unsupported = names.filterNot { it in known }
        if (unsupported.isNotEmpty()) {
            throw IOException(
                "مدل embedding ورودی پشتیبانی‌نشده دارد: ${unsupported.joinToString()}؛ " +
                    "این خروجی با توکنایزر BERT سازگار نیست."
            )
        }
        return InputBinding(
            ids = ids,
            mask = mask,
            tokenTypes = tokenTypes,
            positionIds = positionIds
        )
    }

    override fun close() {
        runCatching { session.close() }
        runCatching { sessionOptions.close() }
    }

    private companion object {
        val OUTPUT_PREFERENCE = listOf(
            "sentence_embedding",
            "pooler_output",
            "last_hidden_state",
            "token_embeddings",
            "output"
        )
    }
}
