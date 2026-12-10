package com.sudutcorp.sudutbulat.core.export

import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.UnitType
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val UTF8_BOM = "\uFEFF"
private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
private val DATE_ISO_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", ID_LOCALE)
private val DATE_COMPACT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", ID_LOCALE)
private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", ID_LOCALE)
private val DATE_TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", ID_LOCALE)

fun sanitizePathSegment(raw: String, fallback: String = "semua_outlet"): String {
    val cleaned = raw
        .trim()
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9\\-_]+"), "_")
        .replace(Regex("_+"), "_")
        .trim('_', '-')
    return cleaned.ifBlank { fallback }.take(64)
}

fun escapeCsvCell(raw: String, delimiter: Char): String {
    // Prefix dangerous spreadsheet formula starters to prevent CSV formula injection in Excel/Sheets.
    val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
        "'$raw"
    } else {
        raw
    }
    val needsQuoting = safe.contains(delimiter) ||
        safe.contains('"') ||
        safe.contains('\n') ||
        safe.contains('\r')
    return if (needsQuoting) {
        "\"${safe.replace("\"", "\"\"")}\""
    } else {
        safe
    }
}

fun resolvePeriodRange(
    preset: CsvPeriodPreset,
    customStartMillis: Long?,
    customEndMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): Pair<LocalDate?, LocalDate?> {
    val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    return when (preset) {
        CsvPeriodPreset.TODAY -> today to today
        CsvPeriodPreset.DAYS_7 -> today.minusDays(6) to today
        CsvPeriodPreset.DAYS_30 -> today.minusDays(29) to today
        CsvPeriodPreset.MONTHS_3 -> today.minusDays(89) to today
        CsvPeriodPreset.MONTHS_6 -> today.minusMonths(6).plusDays(1) to today
        CsvPeriodPreset.YEAR_1 -> today.minusYears(1).plusDays(1) to today
        CsvPeriodPreset.ALL_TIME -> null to null
        CsvPeriodPreset.CUSTOM_RANGE -> {
            // Material3 DatePicker returns UTC midnight millis.
            val start = customStartMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
            val end = customEndMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
            if (start != null && end != null && start.isAfter(end)) end to start else start to end
        }
    }
}

fun filterReportsForExport(
    dataset: CsvExportDataset,
    request: CsvExportRequest,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): List<DailyReport> {
    if (!request.singleReportId.isNullOrBlank()) {
        return dataset.reports.filter { it.id == request.singleReportId }
    }

    val (startDate, endDate) = resolvePeriodRange(
        preset = request.periodPreset,
        customStartMillis = request.customStartDateMillis,
        customEndMillis = request.customEndDateMillis,
        nowMillis = nowMillis,
        zoneId = zoneId
    )

    return dataset.reports
        .filter { report ->
            if (!request.outletId.isNullOrBlank() && report.outletId != request.outletId) {
                return@filter false
            }
            val matchesReview = when (request.reviewFilter) {
                ReportReviewFilter.ALL -> true
                ReportReviewFilter.NEEDS_REVIEW -> report.reviewStatus == ReportReviewStatus.PENDING
                ReportReviewFilter.REJECTED -> report.reviewStatus == ReportReviewStatus.REJECTED
                ReportReviewFilter.APPROVED -> report.reviewStatus == ReportReviewStatus.APPROVED
            }
            if (!matchesReview) return@filter false

            val reportDate = Instant.ofEpochMilli(report.date.toDate().time).atZone(zoneId).toLocalDate()
            if (startDate != null && reportDate.isBefore(startDate)) return@filter false
            if (endDate != null && reportDate.isAfter(endDate)) return@filter false
            true
        }
        .sortedByDescending { it.date.toDate().time }
}

fun buildCsvFilePreviewPath(
    dataset: CsvExportDataset,
    request: CsvExportRequest,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): Pair<String, String> {
    val outletMap = dataset.outlets.associateBy { it.id }
    val singleReport = request.singleReportId?.let { id -> dataset.reports.firstOrNull { it.id == id } }

    val targetOutletId = singleReport?.outletId ?: request.outletId
    val outletFolder = if (!targetOutletId.isNullOrBlank()) {
        val outlet = outletMap[targetOutletId]
        sanitizePathSegment(outlet?.let(::formatOutletDisplayName) ?: targetOutletId)
    } else {
        "semua_outlet"
    }

    val fileName = if (singleReport != null) {
        val dateStr = Instant.ofEpochMilli(singleReport.date.toDate().time)
            .atZone(zoneId)
            .toLocalDate()
            .format(DATE_ISO_FMT)
        val safeId = sanitizePathSegment(singleReport.id, fallback = "report")
        "laporan_${safeId}_${dateStr}.csv"
    } else {
        val formatSlug = when (request.format) {
            CsvExportFormat.COMPLETE -> "lengkap"
            CsvExportFormat.FLAT_TABLE -> "tabel"
            CsvExportFormat.OUTLET_RECAP -> "rekap_outlet"
        }
        val (startDate, endDate) = resolvePeriodRange(
            preset = request.periodPreset,
            customStartMillis = request.customStartDateMillis,
            customEndMillis = request.customEndDateMillis,
            nowMillis = nowMillis,
            zoneId = zoneId
        )
        val rangeSlug = when {
            startDate != null && endDate != null ->
                "${startDate.format(DATE_COMPACT_FMT)}_${endDate.format(DATE_COMPACT_FMT)}"
            startDate != null -> "mulai_${startDate.format(DATE_COMPACT_FMT)}"
            endDate != null -> "sampai_${endDate.format(DATE_COMPACT_FMT)}"
            else -> "semua_${Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().format(DATE_COMPACT_FMT)}"
        }
        "laporan_${formatSlug}_${rangeSlug}.csv"
    }

    return outletFolder to fileName
}

fun buildReportCsv(
    dataset: CsvExportDataset,
    request: CsvExportRequest,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): BuiltCsvPayload {
    val filteredReports = filterReportsForExport(dataset, request, nowMillis, zoneId)
    val (outletFolder, fileName) = buildCsvFilePreviewPath(dataset, request, nowMillis, zoneId)

    val delimiter = request.delimiter.char
    val outletMap = dataset.outlets.associateBy { it.id }
    val productMap = dataset.products.associateBy { it.id }
    val materialMap = dataset.materials.associateBy { it.id }
    val userMap = dataset.users.associateBy { it.id }

    val reportIds = filteredReports.map { it.id }.toSet()
    val productsByReport = dataset.reportProducts
        .filter { it.dailyReportId in reportIds }
        .groupBy { it.dailyReportId }
    val expensesByReport = dataset.expenses
        .filter { it.dailyReportId in reportIds }
        .groupBy { it.dailyReportId.orEmpty() }
    val damagedByReport = dataset.damagedMaterials
        .filter { it.dailyReportId in reportIds }
        .groupBy { it.dailyReportId }

    val sb = StringBuilder(UTF8_BOM)
    fun row(vararg cells: Any?) {
        cells.forEachIndexed { index, cell ->
            if (index > 0) sb.append(delimiter)
            val text = when (cell) {
                null -> ""
                is Long, is Int, is Double, is Float -> cell.toString()
                else -> escapeCsvCell(cell.toString(), delimiter)
            }
            sb.append(text)
        }
        sb.append("\r\n")
    }

    fun outletLabel(outletId: String): String =
        outletMap[outletId]?.let(::formatOutletDisplayName) ?: outletId

    fun userLabel(userId: String?): String {
        if (userId.isNullOrBlank()) return "-"
        return userMap[userId]?.name?.takeIf { it.isNotBlank() } ?: userId
    }

    fun reportDateStr(report: DailyReport): String =
        Instant.ofEpochMilli(report.date.toDate().time).atZone(zoneId).toLocalDate().format(DATE_ISO_FMT)

    fun reportTimeStr(report: DailyReport): String =
        Instant.ofEpochMilli(report.date.toDate().time).atZone(zoneId).toLocalTime().format(TIME_FMT)

    val exportedAtStr = Instant.ofEpochMilli(nowMillis).atZone(zoneId).format(DATE_TIME_FMT)
    val (startDate, endDate) = resolvePeriodRange(
        preset = request.periodPreset,
        customStartMillis = request.customStartDateMillis,
        customEndMillis = request.customEndDateMillis,
        nowMillis = nowMillis,
        zoneId = zoneId
    )
    val periodText = when {
        !request.singleReportId.isNullOrBlank() ->
            filteredReports.firstOrNull()?.let(::reportDateStr) ?: "-"
        startDate != null && endDate != null ->
            "${startDate.format(DATE_ISO_FMT)} s/d ${endDate.format(DATE_ISO_FMT)}"
        else -> "Semua Waktu"
    }
    val scopeOutletText = when {
        !request.singleReportId.isNullOrBlank() ->
            filteredReports.firstOrNull()?.outletId?.let(::outletLabel) ?: "-"
        !request.outletId.isNullOrBlank() -> outletLabel(request.outletId)
        else -> "Semua Outlet"
    }

    val effectiveFormat = if (!request.singleReportId.isNullOrBlank()) {
        CsvExportFormat.COMPLETE
    } else {
        request.format
    }

    when (effectiveFormat) {
        CsvExportFormat.FLAT_TABLE -> {
            row(
                "ID Laporan",
                "Tanggal",
                "Waktu",
                "Outlet",
                "Staf Pengirim",
                "Status Review",
                "Peninjau",
                "Catatan Review",
                "Produk Terjual (pcs)",
                "Omzet Tunai (Rp)",
                "Omzet QRIS (Rp)",
                "Total Omzet (Rp)",
                "Total Pengeluaran (Rp)",
                "Bahan Rusak (Unit)",
                "Est. Rugi Bahan Rusak (Rp)",
                "Setoran Bersih (Rp)",
                "Rincian Produk",
                "Rincian Pengeluaran",
                "Rincian Bahan Rusak"
            )
            filteredReports.forEach { report ->
                val prods = productsByReport[report.id].orEmpty()
                val exps = expensesByReport[report.id].orEmpty()
                val dmgs = damagedByReport[report.id].orEmpty()
                val totalExp = exps.sumOf { it.amount }
                val totalDmgQty = dmgs.sumOf { it.quantity }
                val estDmgLoss = dmgs.sumOf { it.quantity.toLong() * (materialMap[it.materialId]?.cost ?: 0L) }
                val netDeposit = (report.totalRevenue - totalExp).coerceAtLeast(0L)

                val prodSummary = prods.joinToString(" | ") { rp ->
                    val name = productMap[rp.productId]?.name ?: rp.productId
                    "$name x${rp.quantity} (${rp.subtotal})"
                }
                val expSummary = exps.joinToString(" | ") { exp ->
                    val cat = expenseCategoryLabel(exp.category)
                    val noteSuffix = exp.note?.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
                    "$cat: ${exp.amount}$noteSuffix"
                }
                val dmgSummary = dmgs.joinToString(" | ") { dmg ->
                    val mat = materialMap[dmg.materialId]
                    val name = mat?.name ?: dmg.materialId
                    val unit = unitLabel(mat?.unit)
                    val noteSuffix = dmg.note?.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
                    "$name ${dmg.quantity} $unit$noteSuffix"
                }

                row(
                    report.id,
                    reportDateStr(report),
                    reportTimeStr(report),
                    outletLabel(report.outletId),
                    userLabel(report.createdBy),
                    reviewStatusLabel(report.reviewStatus),
                    userLabel(report.reviewedBy),
                    report.reviewNote.orEmpty(),
                    report.totalSold,
                    report.cashRevenue,
                    report.qrisRevenue,
                    report.totalRevenue,
                    totalExp,
                    totalDmgQty,
                    estDmgLoss,
                    netDeposit,
                    prodSummary,
                    expSummary,
                    dmgSummary
                )
            }
        }

        CsvExportFormat.OUTLET_RECAP -> {
            row("REKAP PERFORMA OUTLET SUDUTBULAT")
            row("Periode", periodText)
            row("Tanggal Export", exportedAtStr)
            row("Diekspor Oleh", request.exportedByName.ifBlank { "-" })
            row()
            row(
                "Outlet",
                "Jumlah Laporan",
                "Total Produk Terjual (pcs)",
                "Omzet Tunai (Rp)",
                "Omzet QRIS (Rp)",
                "Total Omzet (Rp)",
                "Total Pengeluaran (Rp)",
                "Bahan Rusak (Unit)",
                "Est. Rugi Bahan Rusak (Rp)",
                "Setoran Bersih (Rp)"
            )
            val grouped = filteredReports.groupBy { it.outletId }
                .entries
                .sortedByDescending { (_, list) -> list.sumOf { it.totalRevenue } }

            var grandReports = 0
            var grandSold = 0
            var grandCash = 0L
            var grandQris = 0L
            var grandRev = 0L
            var grandExp = 0L
            var grandDmgQty = 0
            var grandDmgLoss = 0L
            var grandNet = 0L

            grouped.forEach { (outletId, list) ->
                val sold = list.sumOf { it.totalSold }
                val cash = list.sumOf { it.cashRevenue }
                val qris = list.sumOf { it.qrisRevenue }
                val rev = cash + qris
                val exp = list.sumOf { rep -> expensesByReport[rep.id].orEmpty().sumOf { it.amount } }
                val dmgQty = list.sumOf { rep -> damagedByReport[rep.id].orEmpty().sumOf { it.quantity } }
                val dmgLoss = list.sumOf { rep ->
                    damagedByReport[rep.id].orEmpty().sumOf { d ->
                        d.quantity.toLong() * (materialMap[d.materialId]?.cost ?: 0L)
                    }
                }
                val net = (rev - exp).coerceAtLeast(0L)

                grandReports += list.size
                grandSold += sold
                grandCash += cash
                grandQris += qris
                grandRev += rev
                grandExp += exp
                grandDmgQty += dmgQty
                grandDmgLoss += dmgLoss
                grandNet += net

                row(
                    outletLabel(outletId),
                    list.size,
                    sold,
                    cash,
                    qris,
                    rev,
                    exp,
                    dmgQty,
                    dmgLoss,
                    net
                )
            }
            row(
                "TOTAL KESELURUHAN",
                grandReports,
                grandSold,
                grandCash,
                grandQris,
                grandRev,
                grandExp,
                grandDmgQty,
                grandDmgLoss,
                grandNet
            )
        }

        CsvExportFormat.COMPLETE -> {
            val totalCash = filteredReports.sumOf { it.cashRevenue }
            val totalQris = filteredReports.sumOf { it.qrisRevenue }
            val totalRev = totalCash + totalQris
            val totalSold = filteredReports.sumOf { it.totalSold }
            val allExps = filteredReports.flatMap { expensesByReport[it.id].orEmpty() }
            val allDmgs = filteredReports.flatMap { damagedByReport[it.id].orEmpty() }
            val totalExp = allExps.sumOf { it.amount }
            val totalDmgQty = allDmgs.sumOf { it.quantity }
            val totalDmgLoss = allDmgs.sumOf { it.quantity.toLong() * (materialMap[it.materialId]?.cost ?: 0L) }
            val totalNet = (totalRev - totalExp).coerceAtLeast(0L)

            // 1. Metadata
            row("LAPORAN PENJUALAN SUDUTBULAT")
            row("Cakupan Outlet", scopeOutletText)
            row("Periode", periodText)
            row("Filter Status", request.reviewFilter.label)
            row("Tanggal Export", exportedAtStr)
            row("Diekspor Oleh", request.exportedByName.ifBlank { "-" })
            row()

            // 2. Ringkasan Eksekutif
            row("RINGKASAN EKSEKUTIF")
            row("Metrik", "Nilai")
            row("Jumlah Laporan", filteredReports.size)
            row("Total Produk Terjual (pcs)", totalSold)
            row("Total Omzet Tunai (Rp)", totalCash)
            row("Total Omzet QRIS (Rp)", totalQris)
            row("Total Omzet Kotor (Rp)", totalRev)
            row("Total Pengeluaran Operasional (Rp)", totalExp)
            row("Total Bahan Rusak (Unit)", totalDmgQty)
            row("Estimasi Rugi Bahan Rusak (Rp)", totalDmgLoss)
            row("Estimasi Setoran Bersih (Rp)", totalNet)
            row()

            // 3. Daftar Laporan Harian
            row("DAFTAR LAPORAN HARIAN")
            row(
                "ID Laporan",
                "Tanggal",
                "Waktu",
                "Outlet",
                "Staf Pengirim",
                "Status Review",
                "Peninjau",
                "Catatan Review",
                "Produk Terjual (pcs)",
                "Omzet Tunai (Rp)",
                "Omzet QRIS (Rp)",
                "Total Omzet (Rp)",
                "Total Pengeluaran (Rp)",
                "Bahan Rusak (Unit)",
                "Est. Rugi Rusak (Rp)",
                "Setoran Bersih (Rp)"
            )
            filteredReports.forEach { report ->
                val exps = expensesByReport[report.id].orEmpty()
                val dmgs = damagedByReport[report.id].orEmpty()
                val repExp = exps.sumOf { it.amount }
                val repDmgQty = dmgs.sumOf { it.quantity }
                val repDmgLoss = dmgs.sumOf { it.quantity.toLong() * (materialMap[it.materialId]?.cost ?: 0L) }
                val repNet = (report.totalRevenue - repExp).coerceAtLeast(0L)
                row(
                    report.id,
                    reportDateStr(report),
                    reportTimeStr(report),
                    outletLabel(report.outletId),
                    userLabel(report.createdBy),
                    reviewStatusLabel(report.reviewStatus),
                    userLabel(report.reviewedBy),
                    report.reviewNote.orEmpty(),
                    report.totalSold,
                    report.cashRevenue,
                    report.qrisRevenue,
                    report.totalRevenue,
                    repExp,
                    repDmgQty,
                    repDmgLoss,
                    repNet
                )
            }
            row()

            // 4. Rincian Produk Terjual
            row("RINCIAN PRODUK TERJUAL")
            row("ID Laporan", "Tanggal", "Outlet", "Nama Produk", "Qty", "Harga Satuan (Rp)", "Subtotal (Rp)")
            filteredReports.forEach { report ->
                val dateStr = reportDateStr(report)
                val outName = outletLabel(report.outletId)
                productsByReport[report.id].orEmpty().forEach { rp ->
                    row(
                        report.id,
                        dateStr,
                        outName,
                        productMap[rp.productId]?.name ?: rp.productId,
                        rp.quantity,
                        rp.price,
                        rp.subtotal
                    )
                }
            }
            row()

            // 5. Rincian Pengeluaran Operasional
            row("RINCIAN PENGELUARAN OPERASIONAL")
            row("ID Laporan", "Tanggal", "Outlet", "Kategori", "Nominal (Rp)", "Catatan")
            filteredReports.forEach { report ->
                val dateStr = reportDateStr(report)
                val outName = outletLabel(report.outletId)
                expensesByReport[report.id].orEmpty().forEach { exp ->
                    row(
                        report.id,
                        dateStr,
                        outName,
                        expenseCategoryLabel(exp.category),
                        exp.amount,
                        exp.note.orEmpty()
                    )
                }
            }
            row()

            // 6. Rincian Bahan Rusak
            row("RINCIAN BAHAN RUSAK / TERBUANG")
            row("ID Laporan", "Tanggal", "Outlet", "Nama Bahan", "Qty", "Satuan", "Estimasi Rugi (Rp)", "Catatan")
            filteredReports.forEach { report ->
                val dateStr = reportDateStr(report)
                val outName = outletLabel(report.outletId)
                damagedByReport[report.id].orEmpty().forEach { dmg ->
                    val mat = materialMap[dmg.materialId]
                    val loss = dmg.quantity.toLong() * (mat?.cost ?: 0L)
                    row(
                        report.id,
                        dateStr,
                        outName,
                        mat?.name ?: dmg.materialId,
                        dmg.quantity,
                        unitLabel(mat?.unit),
                        loss,
                        dmg.note.orEmpty()
                    )
                }
            }
        }
    }

    return BuiltCsvPayload(
        content = sb.toString(),
        outletFolderSegment = outletFolder,
        fileName = fileName,
        reportCount = filteredReports.size
    )
}

private fun formatOutletDisplayName(outlet: Outlet): String =
    if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"

private fun expenseCategoryLabel(category: ExpenseCategory): String = when (category) {
    ExpenseCategory.GAS -> "Gas & bahan bakar"
    ExpenseCategory.PLASTIC_BAG -> "Plastik & tusuk"
    ExpenseCategory.OTHER -> "Lainnya"
}

private fun unitLabel(unit: UnitType?): String = when (unit) {
    UnitType.UNIT -> "pak"
    UnitType.GR -> "gr"
    UnitType.ML -> "ml"
    UnitType.PCS, null -> "pcs"
}

private fun reviewStatusLabel(status: ReportReviewStatus): String = when (status) {
    ReportReviewStatus.PENDING -> "Menunggu Review"
    ReportReviewStatus.APPROVED -> "Disetujui"
    ReportReviewStatus.REJECTED -> "Ditolak"
}
