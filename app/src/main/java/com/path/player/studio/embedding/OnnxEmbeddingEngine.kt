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

    private val tokenizer: WordPieceTokenizer
    private val environment: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val sessionOptions: OrtSession.SessionOptions
    private val session: OrtSession
    private val outputName: String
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
        outputName = session.outputNames.firstOrNull()
            ?: throw IOException("مدل embedding هیچ خروجی ندارد.")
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
        val inputIds = OnnxTensor.createTensor(
            environment,
            arrayOf(encoded.inputIds)
        )
        val attention = OnnxTensor.createTensor(
            environment,
            arrayOf(encoded.attentionMask)
        )
        val tokenTypes = OnnxTensor.createTensor(
            environment,
            arrayOf(encoded.tokenTypeIds)
        )
        try {
            val inputs = HashMap<String, OnnxTensor>(3)
            inputs["input_ids"] = inputIds
            inputs["attention_mask"] = attention
            inputs["token_type_ids"] = tokenTypes
            session.run(inputs).use { result ->
                val tensor = result.get(0) as? OnnxTensor
                    ?: throw IOException("خروجی مدل embedding نامعتبر است.")
                val buffer = tensor.floatBuffer
                val floats = FloatArray(buffer.remaining())
                buffer.get(floats)
                return when (outputRank) {
                    2 -> VectorMath.l2Normalize(floats)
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
            runCatching { inputIds.close() }
            runCatching { attention.close() }
            runCatching { tokenTypes.close() }
        }
    }

    private fun resolveDimensions(): Int {
        // A single probe run gives the true hidden size even when the model shape is dynamic.
        val encoded = tokenizer.encode("probe")
        val inputIds = OnnxTensor.createTensor(environment, arrayOf(encoded.inputIds))
        val attention = OnnxTensor.createTensor(environment, arrayOf(encoded.attentionMask))
        val tokenTypes = OnnxTensor.createTensor(environment, arrayOf(encoded.tokenTypeIds))
        try {
            val inputs = mapOf(
                "input_ids" to inputIds,
                "attention_mask" to attention,
                "token_type_ids" to tokenTypes
            )
            session.run(inputs).use { result ->
                val tensor = result.get(0) as OnnxTensor
                val total = tensor.floatBuffer.remaining()
                return when (outputRank) {
                    2 -> total
                    else -> total / encoded.inputIds.size
                }
            }
        } finally {
            runCatching { inputIds.close() }
            runCatching { attention.close() }
            runCatching { tokenTypes.close() }
        }
    }

    override fun close() {
        runCatching { session.close() }
        runCatching { sessionOptions.close() }
    }
}
