package com.sudutcorp.sudutbulat.feature.aichat

import kotlinx.coroutines.delay

data class AiAssistantReply(
    val content: String,
    val evidence: AiEvidenceCardUi? = null
)

interface AiChatAssistantClient {
    suspend fun generateReply(
        prompt: String,
        history: List<AiChatMessageUi>
    ): AiAssistantReply

    fun invalidateDataCache() {}
}

// shortcut: static mock responses retained for unit tests and offline previews
class StaticAiChatAssistantClient(
    private val simulatedDelayMs: Long = 550L
) : AiChatAssistantClient {

    override suspend fun generateReply(
        prompt: String,
        history: List<AiChatMessageUi>
    ): AiAssistantReply {
        if (simulatedDelayMs > 0L) delay(simulatedDelayMs)
        val normalized = prompt.lowercase()
        return when {
            normalized.contains("rusak") ||
                normalized.contains("tidak menguntungkan") ||
                normalized.contains("rugi") -> profitabilityAndDamageReply()

            normalized.contains("diperbanyak") &&
                (normalized.contains("event") ||
                    normalized.contains("akhir pekan") ||
                    normalized.contains("weekend") ||
                    normalized.contains("libur")) -> eventRecommendationReply()

            normalized.contains("diperbanyak") ||
                normalized.contains("stok") ||
                normalized.contains("suplai") -> supplyRecommendationReply()

            else -> salesSummaryReply()
        }
    }

    private fun profitabilityAndDamageReply() = AiAssistantReply(
        content = """
            **Kesimpulan:**
            Varian **Tahu Bulat Keju** paling perlu dievaluasi: omzet satuannya terendah sekaligus bahan mentahnya menyumbang kerugian rusak terbesar.
            • Kurangi preset distribusi pagi **Tahu Bulat Keju Mentah** di **Outlet Dago** sebesar 15–20%.
            • Dorong penjualan varian Keju dalam **paket 5 pcs** agar perputaran stok lebih cepat.

            **Bukti Pendukung:**
            • Omzet terendah: Tahu Bulat Keju Satuan Rp 1.420.000 (7% total omzet, 30 hari terakhir).
            • Kerugian rusak tertinggi: Tahu Bulat Keju Mentah 84 pcs (Rp 336.000), 52% terjadi di Outlet Dago karena basi.

            *Catatan: Pemetaan resep Produk ↔ Bahan belum tersedia, sehingga omzet produk dan kerugian bahan dilaporkan terpisah.*
        """.trimIndent(),
        evidence = AiEvidenceCardUi(
            periodLabel = "30 Hari Terakhir",
            outletScope = "Semua Outlet (4)",
            confidence = AiConfidenceLevel.MEDIUM,
            metrics = listOf(
                AiEvidenceMetricUi("Omzet Terendah", "Keju Satuan • Rp 1,42 jt"),
                AiEvidenceMetricUi("Rugi Bahan Rusak", "Rp 456.000"),
                AiEvidenceMetricUi("Rusak Tertinggi", "Keju Mentah • 84 pcs"),
                AiEvidenceMetricUi("Outlet Tertinggi", "Outlet Dago (52%)")
            ),
            note = "Mode pratinjau statis. Pemetaan resep Produk ↔ Bahan belum tersedia sehingga omzet produk dan kerugian bahan dilaporkan terpisah."
        )
    )

    private fun supplyRecommendationReply() = AiAssistantReply(
        content = """
            **Kesimpulan:**
            Fokuskan penambahan suplai pagi pada **Tahu Bulat Original** di **Outlet Dipatiukur** dan **Tahu Bulat Pedas** di **Outlet Antapani**.
            • **Outlet Dipatiukur:** Tambah preset Tahu Bulat Original (+20%) dan Saus Sambal (+15%).
            • **Outlet Antapani:** Tambah Tahu Bulat Pedas (+15%), pertahankan Original.
            • **Outlet Dago:** Tahan penambahan varian Keju hingga rasio rusak turun di bawah 5%.

            **Bukti Pendukung:**
            • Outlet Dipatiukur mencatat 9x request stok tambahan (ADDITIONAL) dengan rasio rusak Original hanya 1,8%.
            • Penjualan Tahu Bulat Pedas di Outlet Antapani naik +24% dalam 7 hari terakhir dibanding rata-rata 30 hari.
        """.trimIndent(),
        evidence = AiEvidenceCardUi(
            periodLabel = "30 Hari Terakhir",
            outletScope = "3 Outlet Prioritas",
            confidence = AiConfidenceLevel.HIGH,
            metrics = listOf(
                AiEvidenceMetricUi("Request Tambahan", "Dipatiukur • 9x"),
                AiEvidenceMetricUi("Tren Tertinggi", "Pedas Antapani +24%"),
                AiEvidenceMetricUi("Rasio Rusak Aman", "Original • 1,8%"),
                AiEvidenceMetricUi("Perlu Evaluasi", "Keju Dago • 11,4%")
            ),
            note = "Mode pratinjau statis. Pada integrasi penuh, angka dihitung otomatis dari material_distributions dan daily_reports."
        )
    )

    private fun eventRecommendationReply() = AiAssistantReply(
        content = """
            **Kesimpulan:**
            Untuk akhir pekan atau event, prioritaskan penambahan stok **Tahu Bulat Original (Paket 5 pcs)** dan **Tahu Bulat Pedas (Paket 5 pcs)** sekitar **+20–30%**, terutama di **Outlet Dipatiukur** dan **Buahbatu**, beserta pelengkap (plastik & saus).

            **Bukti Pendukung:**
            • Rata-rata omzet akhir pekan naik **+34%** dibanding hari kerja (60 hari terakhir).
            • Varian Original & Pedas Paket 5 pcs menyumbang **76%** transaksi saat hari ramai.

            *Catatan: Data historis event khusus belum tercatat di database; saran ini menggunakan pola akhir pekan terdekat sebagai acuan awal.*
        """.trimIndent(),
        evidence = AiEvidenceCardUi(
            periodLabel = "60 Hari Terakhir",
            outletScope = "Semua Outlet (4)",
            confidence = AiConfidenceLevel.LOW,
            metrics = listOf(
                AiEvidenceMetricUi("Lonjakan Weekend", "+34% vs Weekday"),
                AiEvidenceMetricUi("Kontribusi Paket 5", "76% Transaksi Ramai"),
                AiEvidenceMetricUi("Data Event Khusus", "Belum Tersedia"),
                AiEvidenceMetricUi("Buffer Disarankan", "+20% s.d. +30%")
            ),
            note = "Belum ada data historis event khusus di Firestore; rekomendasi memakai pola akhir pekan terdekat."
        )
    )

    private fun salesSummaryReply() = AiAssistantReply(
        content = """
            **Kesimpulan:**
            Performa 30 hari terakhir solid dengan **Outlet Dipatiukur** sebagai penyumbang terbaik (melampaui target harian). Pertahankan pasokan pagi Dipatiukur dan tinjau pengeluaran operasional outlet dengan margin terendah.

            **Bukti Pendukung:**
            • Total omzet **Rp 21.850.000** (Cash 58% • QRIS 42%) dari **14.560 pcs** terjual di 4 outlet aktif.
            • Pencapaian tertinggi: **Outlet Dipatiukur (114% target harian)**.
        """.trimIndent(),
        evidence = AiEvidenceCardUi(
            periodLabel = "30 Hari Terakhir",
            outletScope = "Semua Outlet (4)",
            confidence = AiConfidenceLevel.HIGH,
            metrics = listOf(
                AiEvidenceMetricUi("Total Omzet", "Rp 21,85 jt"),
                AiEvidenceMetricUi("Produk Terjual", "14.560 pcs"),
                AiEvidenceMetricUi("Cash / QRIS", "58% / 42%"),
                AiEvidenceMetricUi("Outlet Terbaik", "Dipatiukur (114%)")
            ),
            note = "Mode pratinjau statis. Integrasi Firestore + Gemini akan menggantikan angka ini dengan data real-time."
        )
    )
}
