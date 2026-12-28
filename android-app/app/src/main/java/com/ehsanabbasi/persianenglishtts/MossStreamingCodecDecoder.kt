package com.ehsanabbasi.persianenglishtts

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OnnxTensorLike
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer
import java.nio.IntBuffer
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stateful incremental MOSS audio-codec decoder.
 * It uses the model's official decode_step graph and preserves its KV caches
 * between generated audio-frame batches.
 */
internal class MossStreamingCodecDecoder(
    codecDir: File,
    metadataFile: File,
    private val env: OrtEnvironment,
    sessionOptions: OrtSession.SessionOptions,
    private val numQuantizers: Int,
) : Closeable {
    private val metadata = JSONObject(metadataFile.readText(Charsets.UTF_8))
    private val streamSpec = metadata.getJSONObject("streaming_decode")
    private val session = env.createSession(
        File(codecDir, metadata.getJSONObject("files").getString("decode_step")).absolutePath,
        sessionOptions,
    )
    private val bindings = readBindings(streamSpec)

    fun newStream(): Stream = Stream()

    inner class Stream internal constructor() : Closeable {
        private var state = createInitialState()
        private var previousResult: OrtSession.Result? = null
        private var closed = false

        fun decode(frames: List<IntArray>): FloatArray {
            check(!closed) { "Streaming codec state is closed" }
            require(frames.isNotEmpty()) { "No audio frames to decode" }
            require(frames.all { it.size == numQuantizers }) { "Unexpected audio-code frame width" }

            val flat = IntArray(frames.size * numQuantizers)
            var offset = 0
            for (frame in frames) for (code in frame) flat[offset++] = code

            val feeds = linkedMapOf<String, OnnxTensorLike>()
            OnnxTensor.createTensor(
                env,
                IntBuffer.wrap(flat),
                longArrayOf(1, frames.size.toLong(), numQuantizers.toLong()),
            ).use { codes ->
                OnnxTensor.createTensor(
                    env,
                    IntBuffer.wrap(intArrayOf(frames.size)),
                    longArrayOf(1),
                ).use { lengths ->
                    feeds["audio_codes"] = codes
                    feeds["audio_code_lengths"] = lengths
                    for (binding in bindings) {
                        feeds[binding.inputName] = state.getValue(binding.inputName)
                    }

                    val outputs = session.run(feeds)
                    try {
                        val audioTensor = outputs.requiredTensor("audio")
                        val audioBatch = audioTensor.value as Array<*>
                        require(audioBatch.isNotEmpty()) { "Streaming codec returned an empty audio batch" }
                        val channelValues = (audioBatch[0] as Array<*>).map { it as FloatArray }
                        require(channelValues.isNotEmpty()) { "Streaming codec returned no audio channels" }
                        val reportedLength = outputs.requiredTensor("audio_lengths").scalarInt()
                        val availableLength = channelValues.minOf { it.size }
                        val validLength = reportedLength.coerceIn(0, availableLength)
                        val mono = FloatArray(validLength) { sample ->
                            channelValues.sumOf { it[sample].toDouble() }.toFloat() /
                                channelValues.size.coerceAtLeast(1)
                        }

                        val nextState = linkedMapOf<String, OnnxTensor>()
                        for (binding in bindings) {
                            nextState[binding.inputName] =
                                outputs.requiredTensor(binding.outputName)
                        }

                        // The new graph run has consumed the previous cache state.
                        previousResult?.close()
                        if (previousResult == null) {
                            state.values.forEach { it.close() }
                        }
                        state = nextState
                        previousResult = outputs
                        return mono
                    } catch (error: Throwable) {
                        outputs.close()
                        throw error
                    }
                }
            }
        }

        override fun close() {
            if (closed) return
            closed = true
            val result = previousResult
            if (result != null) result.close() else state.values.forEach { it.close() }
            state.clear()
        }
    }

    override fun close() {
        session.close()
    }

    private fun createInitialState(): MutableMap<String, OnnxTensor> {
        val result = linkedMapOf<String, OnnxTensor>()
        try {
            for (binding in bindings) {
                val count = binding.shape.fold(1L) { acc, dim -> acc * dim }.toInt()
                val tensor = when (binding.dtype) {
                    "int32" -> {
                        val values = IntArray(count) { if (binding.fillMinusOne) -1 else 0 }
                        OnnxTensor.createTensor(env, IntBuffer.wrap(values), binding.shape)
                    }
                    "float32" -> OnnxTensor.createTensor(
                        env,
                        FloatBuffer.wrap(FloatArray(count)),
                        binding.shape,
                    )
                    else -> error("Unsupported streaming codec tensor type: ${binding.dtype}")
                }
                result[binding.inputName] = tensor
            }
            return result
        } catch (error: Throwable) {
            result.values.forEach { it.close() }
            throw error
        }
    }

    private fun readBindings(spec: JSONObject): List<StateBinding> {
        val result = ArrayList<StateBinding>()
        val transformerOffsets = spec.getJSONArray("transformer_offsets")
        for (i in 0 until transformerOffsets.length()) {
            val item = transformerOffsets.getJSONObject(i)
            result += StateBinding(
                item.getString("input_name"),
                item.getString("output_name"),
                item.getJSONArray("shape").toLongArrayCompat(),
                item.getString("dtype"),
                false,
            )
        }

        val caches = spec.getJSONArray("attention_caches")
        for (i in 0 until caches.length()) {
            val item = caches.getJSONObject(i)
            result += StateBinding(
                item.getString("offset_input_name"),
                item.getString("offset_output_name"),
                item.getJSONArray("offset_shape").toLongArrayCompat(),
                "int32",
                false,
            )
            result += StateBinding(
                item.getString("cached_keys_input_name"),
                item.getString("cached_keys_output_name"),
                item.getJSONArray("cache_shape").toLongArrayCompat(),
                item.getString("cache_dtype"),
                false,
            )
            result += StateBinding(
                item.getString("cached_values_input_name"),
                item.getString("cached_values_output_name"),
                item.getJSONArray("cache_shape").toLongArrayCompat(),
                item.getString("cache_dtype"),
                false,
            )
            result += StateBinding(
                item.getString("cached_positions_input_name"),
                item.getString("cached_positions_output_name"),
                item.getJSONArray("positions_shape").toLongArrayCompat(),
                item.getString("positions_dtype"),
                true,
            )
        }
        require(result.isNotEmpty()) { "Streaming codec metadata has no cache bindings" }
        return result
    }

    private data class StateBinding(
        val inputName: String,
        val outputName: String,
        val shape: LongArray,
        val dtype: String,
        val fillMinusOne: Boolean,
    )

    private fun JSONArray.toLongArrayCompat(): LongArray =
        LongArray(length()) { getInt(it).toLong() }

    private fun OrtSession.Result.requiredTensor(name: String): OnnxTensor =
        get(name).orElseThrow { IllegalStateException("Missing streaming codec output: $name") }
            as OnnxTensor

    private fun OnnxTensor.scalarInt(): Int {
        val raw = value
        return when (raw) {
            is IntArray -> raw.first()
            is LongArray -> raw.first().toInt()
            is Array<*> -> {
                val first = raw.first()
                when (first) {
                    is Int -> first
                    is Long -> first.toInt()
                    is IntArray -> first.first()
                    is LongArray -> first.first().toInt()
                    else -> error("Unsupported audio_lengths tensor value")
                }
            }
            is Int -> raw
            is Long -> raw.toInt()
            else -> error("Unsupported audio_lengths tensor value")
        }
    }
}
