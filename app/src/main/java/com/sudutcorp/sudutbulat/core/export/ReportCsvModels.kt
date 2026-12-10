package com.sudutcorp.sudutbulat.core.export

import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter

enum class CsvPeriodPreset(val label: String, val shortLabel: String) {
    TODAY("Hari Ini", "Hari ini"),
    DAYS_7("7 Hari Terakhir", "7 hari"),
    DAYS_30("30 Hari Terakhir", "30 hari"),
    MONTHS_3("3 Bulan Terakhir", "3 bulan"),
    MONTHS_6("6 Bulan Terakhir", "6 bulan"),
    YEAR_1("1 Tahun Terakhir", "1 tahun"),
    ALL_TIME("Semua Waktu", "Semua"),
    CUSTOM_RANGE("Rentang Custom", "Custom")
}

enum class CsvExportFormat(val label: String, val description: String) {
    COMPLETE(
        label = "Laporan Lengkap",
        description = "Ringkasan + daftar laporan + rincian produk, pengeluaran & bahan rusak"
    ),
    FLAT_TABLE(
        label = "Tabel Datar",
        description = "1 baris per laporan harian, siap untuk PivotTable Excel / Sheets"
    ),
    OUTLET_RECAP(
        label = "Rekap Outlet",
        description = "Ringkasan perbandingan performa per outlet dalam periode terpilih"
    )
}

enum class CsvDelimiter(val char: Char, val label: String) {
    COMMA(',', "Koma (,)"),
    SEMICOLON(';', "Titik Koma (;)")
}

data class CsvExportDataset(
    val reports: List<DailyReport>,
    val reportProducts: List<DailyReportProduct>,
    val expenses: List<DailyReportExpense>,
    val damagedMaterials: List<DailyReportDamagedMaterial>,
    val outlets: List<Outlet>,
    val products: List<Product>,
    val materials: List<Material>,
    val users: List<User>
)

data class CsvExportRequest(
    val outletId: String? = null,
    val periodPreset: CsvPeriodPreset = CsvPeriodPreset.DAYS_30,
    val customStartDateMillis: Long? = null,
    val customEndDateMillis: Long? = null,
    val reviewFilter: ReportReviewFilter = ReportReviewFilter.ALL,
    val format: CsvExportFormat = CsvExportFormat.COMPLETE,
    val delimiter: CsvDelimiter = CsvDelimiter.COMMA,
    val singleReportId: String? = null,
    val exportedByName: String = ""
)

data class BuiltCsvPayload(
    val content: String,
    val outletFolderSegment: String,
    val fileName: String,
    val reportCount: Int
)

data class CsvExportResult(
    val uriString: String,
    val fileName: String,
    val displayPath: String,
    val reportCount: Int
)
