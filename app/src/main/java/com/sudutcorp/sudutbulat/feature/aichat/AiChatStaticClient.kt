package com.sudutcorp.sudutbulat.feature.aichat

import kotlinx.coroutines.delay

data class AiAssistantReply(
    val content: String,
    val evidence: AiEvidenceCardUi? = null
)

fun interface AiChatAssistantClient {
    suspend fun generateReply(
        prompt: String,
        history: List<AiChatMessageUi>
    ): AiAssistantReply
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
            Fakta Data (30 hari terakhir, semua outlet):
            • Produk dengan kontribusi omzet terendah: Tahu Bulat Keju Satuan (Rp 1.420.000; 7% dari total omzet).
            • Kerugian bahan rusak tertinggi: Tahu Bulat Keju Mentah sebesar 84 pcs (estimasi Rp 336.000), diikuti Chilly Oil 6 botol (estimasi Rp 120.000).

            Analisis:
            Tingginya kerusakan Tahu Bulat Keju Mentah paling sering tercatat di Outlet Dago (52% dari total rusak) dengan alasan bahan basi saat tutup toko.

            Rekomendasi:
            • Kurangi preset distribusi pagi Tahu Bulat Keju Mentah di Outlet Dago sebesar 15–20%.
            • Fokuskan paket bundel 5 pcs untuk mempercepat perputaran varian Keju.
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
            Fakta Data (30 hari terakhir):
            • Outlet Dipatiukur mencatat 9 kali permintaan stok tambahan (ADDITIONAL) untuk Tahu Bulat Original Mentah dengan rasio rusak rendah (1,8%).
            • Outlet Antapani mencatat tren penjualan Tahu Bulat Pedas naik +24% dalam 7 hari terakhir dibanding rata-rata 30 hari.

            Rekomendasi Penambahan Suplai per Outlet:
            • Outlet Dipatiukur: Perbanyak preset rutin Tahu Bulat Original (+20%) dan Saus Sambal (+15%).
            • Outlet Antapani: Perbanyak Tahu Bulat Pedas (+15%) dan pertahankan varian Original.
            • Outlet Dago: Tahan penambahan stok varian Keju hingga rasio kerusakan turun di bawah 5%.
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
            Fakta Data Toko (Pola Hari Ramai / Akhir Pekan, 60 hari terakhir):
            • Penjualan akhir pekan (Sabtu–Minggu) rata-rata naik +34% dibanding hari kerja.
            • Di Outlet Dipatiukur & Buahbatu, Tahu Bulat Original Paket 5 pcs dan Pedas Paket 5 pcs menyumbang 76% total transaksi saat hari ramai.

            Saran Umum (Bukan Fakta Data Historis Event):
            • Data historis event spesifik belum tercatat di database. Sebagai acuan awal, gunakan pola hari ramai di atas dengan buffer +20–30% pada varian Original & Pedas Paket 5 pcs, serta siapkan stok bahan pelengkap (plastik & saus).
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
            Fakta Data (30 hari terakhir, semua outlet):
            • Total omzet: Rp 21.850.000 (Cash 58% • QRIS 42%).
            • Total produk terjual: 14.560 pcs di 4 outlet aktif.
            • Outlet dengan pencapaian target terbaik: Outlet Dipatiukur (114% dari target harian).

            Analisis & Saran Singkat:
            Pertumbuhan transaksi QRIS cukup stabil di outlet area kampus. Pertahankan ketersediaan stok pagi di Outlet Dipatiukur dan tinjau kembali pengeluaran operasional di outlet dengan margin terendah.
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
