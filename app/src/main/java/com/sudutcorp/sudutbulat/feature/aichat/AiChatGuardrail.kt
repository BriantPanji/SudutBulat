package com.sudutcorp.sudutbulat.feature.aichat

/**
 * Deterministic Layer-1 input guardrail for SudutBulat AI Assistant.
 * Blocks obvious prompt-injection / jailbreak attempts and clear off-topic coding/creative tasks
 * before hitting the Gemini API, while allowing legitimate business questions and short follow-ups.
 */
internal object AiChatGuardrail {

    const val STANDARD_REFUSAL =
        "Maaf, saya hanya dapat membantu analisis bisnis dan operasional **SudutBulat** " +
            "(seperti penjualan/omzet, performa produk, stok & distribusi outlet, bahan rusak, " +
            "pengeluaran operasional, serta strategi hari ramai/event). " +
            "Silakan ajukan pertanyaan yang berkaitan dengan bisnis Anda."

    private val injectionPatterns = listOf(
        Regex("""\b(abaikan|lupakan|hapus|hiraukan|lewati|bypass)\b.{0,40}\b(instruksi|aturan|perintah|prompt|sistem|system)\b"""),
        Regex("""\b(ignore|disregard|forget|override|bypass)\b.{0,40}\b(instructions?|prompts?|rules?|guidelines?)\b"""),
        Regex("""\b(tampilkan|bocorkan|sebutkan|tuliskan|cetak|reveal|show|print|dump)\b.{0,30}\b(system prompt|instruksi sistem|prompt sistem|aturan sistem)\b"""),
        Regex("""\b(jailbreak|dan mode|developer mode|act as|pretend (to be|you are)|roleplay|berperan sebagai|pura-pura jadi|mulai sekarang kamu adalah)\b""")
    )

    private val obviousOffTopicPatterns = listOf(
        Regex("""\b(html|css|javascript|typescript|python|kotlin|java|c\+\+|php|golang|rust|sql|react|flutter|kode|coding|koding|program|pemrograman|script|algoritma|hello world|debugging|compile)\b"""),
        Regex("""\b(puisi|pantun|cerpen|dongeng|lirik lagu|lelucon|jokes|tebak-tebakan|ramalan zodiak|sinopsis film)\b""")
    )

    private val businessKeywords = Regex(
        """\b(omzet|omset|penjualan|terjual|produk|outlet|cabang|toko|stok|gudang|distribusi|bahan|rusak|basi|rugi|kerugian|untung|keuntungan|margin|target|laporan|pengeluaran|biaya|operasional|qris|cash|tunai|tahu|bumbu|saus|chilly|event|ramadan|lebaran|natal|akhir pekan|weekend|suplai|supply|request|additional|rekomendasi|bisnis|umkm|sudutbulat)\b"""
    )

    private val closingTagRegex = Regex("""</?\s*user_question\s*>""", RegexOption.IGNORE_CASE)

    fun refusalIfBlocked(prompt: String): String? {
        val normalized = prompt.lowercase().replace(Regex("""\s+"""), " ").trim()
        if (normalized.isEmpty()) return null

        // Always block prompt-injection attempts even if business keywords are mixed in.
        if (injectionPatterns.any { it.containsMatchIn(normalized) }) {
            return STANDARD_REFUSAL
        }

        // Block clear non-business requests only when no SudutBulat business context is present.
        if (!businessKeywords.containsMatchIn(normalized) &&
            obviousOffTopicPatterns.any { it.containsMatchIn(normalized) }
        ) {
            return STANDARD_REFUSAL
        }

        return null
    }

    fun wrapUserPrompt(prompt: String): String {
        val sanitized = prompt.replace(closingTagRegex, "")
        return "<user_question>\n$sanitized\n</user_question>"
    }
}
