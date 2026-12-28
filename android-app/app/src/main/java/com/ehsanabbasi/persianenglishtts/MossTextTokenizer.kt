package com.ehsanabbasi.persianenglishtts

import com.sentencepiece.Model
import com.sentencepiece.Scoring
import com.sentencepiece.SentencePieceAlgorithm
import java.io.File
import java.io.IOException
import java.nio.file.Files

/** Adapter for the SentencePiece tokenizer shipped with MOSS-TTS-Nano. */
class MossTextTokenizer private constructor(
    private val model: Model,
    private val algorithm: SentencePieceAlgorithm,
) {
    fun encode(text: String): IntArray {
        require(text.isNotBlank()) { "متن برای تبدیل به گفتار خالی است." }
        val ids = model.encodeNormalized(text, algorithm)
        check(ids.isNotEmpty()) { "توکن‌سازی متن خروجی خالی برگرداند." }
        return ids.map { it.toInt() }.toIntArray()
    }

    companion object {
        @Throws(IOException::class)
        fun load(modelFile: File): MossTextTokenizer {
            require(modelFile.isFile && modelFile.length() > 0L) {
                "فایل tokenizer.model موجود نیست یا خالی است: ${'$'}{modelFile.absolutePath}"
            }
            val canonical = modelFile.canonicalFile
            if (!Files.isReadable(canonical.toPath())) {
                throw IOException("فایل tokenizer.model قابل خواندن نیست.")
            }
            val parsed = Model.parseFrom(canonical.toPath())
            return MossTextTokenizer(
                model = parsed,
                algorithm = SentencePieceAlgorithm(true, Scoring.HIGHEST_SCORE),
            )
        }
    }
}
