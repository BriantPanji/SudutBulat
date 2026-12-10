package com.sudutcorp.sudutbulat.core.export

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.UnitType
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Date

class ReportCsvBuilderTest {

    private val utc = ZoneOffset.UTC
    private val nowMillis = LocalDate.of(2026, 12, 10).atTime(12, 0).toInstant(utc).toEpochMilli()

    private fun ts(year: Int, month: Int, day: Int, hour: Int = 20): Timestamp {
        val millis = LocalDate.of(year, month, day).atTime(hour, 0).toInstant(utc).toEpochMilli()
        return Timestamp(Date(millis))
    }

    private fun sampleDataset(): CsvExportDataset {
        val outlets = listOf(
            Outlet(id = "out_1", name = "Medan Johor", address = "Jl. Johor"),
            Outlet(id = "out_2", name = "Outlet Sudirman", address = "Jl. Sudirman")
        )
        val users = listOf(
            User(id = "u_staff1", name = "Budi Santoso", role = Role.OUTLET, outletId = "out_1"),
            User(id = "u_owner", name = "Owner Utama", role = Role.OWNER)
        )
        val products = listOf(
            Product(id = "p_1", name = "Tahu Bulat Original", price = 5000L),
            Product(id = "p_2", name = "Sotong Pedas", price = 6000L)
        )
        val materials = listOf(
            Material(id = "m_1", name = "Tahu Mentah", unit = UnitType.UNIT, cost = 2000L)
        )
        val reports = listOf(
            DailyReport(
                id = "rep_today",
                outletId = "out_1",
                date = ts(2026, 12, 10),
                cashRevenue = 300_000L,
                qrisRevenue = 200_000L,
                totalSold = 100,
                createdBy = "u_staff1",
                reviewStatus = ReportReviewStatus.APPROVED,
                reviewedBy = "u_owner",
                reviewNote = "Mantap, cocok"
            ),
            DailyReport(
                id = "rep_week",
                outletId = "out_2",
                date = ts(2026, 12, 5),
                cashRevenue = 150_000L,
                qrisRevenue = 100_000L,
                totalSold = 50,
                createdBy = "u_staff1",
                reviewStatus = ReportReviewStatus.PENDING
            ),
            DailyReport(
                id = "rep_old",
                outletId = "out_1",
                date = ts(2026, 10, 1),
                cashRevenue = 400_000L,
                qrisRevenue = 50_000L,
                totalSold = 90,
                createdBy = "u_staff1",
                reviewStatus = ReportReviewStatus.REJECTED,
                reviewNote = "=SUM(A1:A2) selisih"
            )
        )
        val reportProducts = listOf(
            DailyReportProduct(id = "rp_1", dailyReportId = "rep_today", productId = "p_1", quantity = 60, price = 5000L),
            DailyReportProduct(id = "rp_2", dailyReportId = "rep_today", productId = "p_2", quantity = 40, price = 6000L)
        )
        val expenses = listOf(
            DailyReportExpense(id = "e_1", dailyReportId = "rep_today", category = ExpenseCategory.GAS, amount = 45_000L, note = "Gas 3kg, 2 tabung")
        )
        val damaged = listOf(
            DailyReportDamagedMaterial(id = "d_1", dailyReportId = "rep_today", materialId = "m_1", quantity = 3, note = "Pecah di jalan")
        )
        return CsvExportDataset(reports, reportProducts, expenses, damaged, outlets, products, materials, users)
    }

    @Test
    fun escapeCsvCell_protectsFormulaInjectionAndQuotesDelimiters() {
        assertEquals("'=SUM(A1:A2)", escapeCsvCell("=SUM(A1:A2)", ','))
        assertEquals("'+123", escapeCsvCell("+123", ','))
        assertEquals("\"'=cmd,test\"", escapeCsvCell("=cmd,test", ','))
        assertEquals("\"Gas \"\"3kg\"\", ok\"", escapeCsvCell("Gas \"3kg\", ok", ','))
        assertEquals("Gas 3kg, ok", escapeCsvCell("Gas 3kg, ok", ';'))
    }

    @Test
    fun sanitizePathSegment_cleansIllegalCharacters() {
        assertEquals("outlet_medan_johor", sanitizePathSegment("Outlet Medan / Johor!!"))
        assertEquals("semua_outlet", sanitizePathSegment("   "))
    }

    @Test
    fun filterReports_respectsPeriodOutletAndReviewStatus() {
        val ds = sampleDataset()

        val days7 = filterReportsForExport(
            ds,
            CsvExportRequest(periodPreset = CsvPeriodPreset.DAYS_7),
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals(listOf("rep_today", "rep_week"), days7.map { it.id })

        val outlet1Only = filterReportsForExport(
            ds,
            CsvExportRequest(outletId = "out_1", periodPreset = CsvPeriodPreset.ALL_TIME),
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals(listOf("rep_today", "rep_old"), outlet1Only.map { it.id })

        val rejectedOnly = filterReportsForExport(
            ds,
            CsvExportRequest(periodPreset = CsvPeriodPreset.ALL_TIME, reviewFilter = ReportReviewFilter.REJECTED),
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals(listOf("rep_old"), rejectedOnly.map { it.id })
    }

    @Test
    fun buildReportCsv_singleReport_hasExpectedFolderFileNameAndDetails() {
        val ds = sampleDataset()
        val payload = buildReportCsv(
            dataset = ds,
            request = CsvExportRequest(singleReportId = "rep_today", exportedByName = "Owner Utama"),
            nowMillis = nowMillis,
            zoneId = utc
        )

        assertEquals("outlet_medan_johor", payload.outletFolderSegment)
        assertEquals("laporan_rep_today_2026-12-10.csv", payload.fileName)
        assertEquals(1, payload.reportCount)
        assertTrue(payload.content.startsWith("\uFEFF"))
        assertTrue(payload.content.contains("Tahu Bulat Original"))
        assertTrue(payload.content.contains("Gas & bahan bakar"))
        assertTrue(payload.content.contains("Tahu Mentah"))
        assertTrue(payload.content.contains("455000")) // net deposit: 500_000 - 45_000
    }

    @Test
    fun buildReportCsv_flatAndOutletRecap_supportSemicolonAndProtectFormulas() {
        val ds = sampleDataset()

        val flat = buildReportCsv(
            dataset = ds,
            request = CsvExportRequest(
                periodPreset = CsvPeriodPreset.ALL_TIME,
                format = CsvExportFormat.FLAT_TABLE,
                delimiter = CsvDelimiter.SEMICOLON
            ),
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals("semua_outlet", flat.outletFolderSegment)
        assertEquals(3, flat.reportCount)
        assertTrue(flat.content.contains("ID Laporan;Tanggal;Waktu"))
        assertTrue(flat.content.contains("'=SUM(A1:A2) selisih"))
        assertFalse(flat.content.contains(";\"=SUM(A1:A2)"))

        val recap = buildReportCsv(
            dataset = ds,
            request = CsvExportRequest(
                periodPreset = CsvPeriodPreset.ALL_TIME,
                format = CsvExportFormat.OUTLET_RECAP
            ),
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertTrue(recap.content.contains("REKAP PERFORMA OUTLET SUDUTBULAT"))
        assertTrue(recap.content.contains("Outlet Medan Johor"))
        assertTrue(recap.content.contains("Outlet Sudirman"))
        assertTrue(recap.content.contains("TOTAL KESELURUHAN,3,240"))
    }

    @Test
    fun resolvePeriodRange_supports6MonthsAnd1Year() {
        val (s6, e6) = resolvePeriodRange(
            preset = CsvPeriodPreset.MONTHS_6,
            customStartMillis = null,
            customEndMillis = null,
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals(LocalDate.of(2026, 6, 11), s6)
        assertEquals(LocalDate.of(2026, 12, 10), e6)

        val (s1y, e1y) = resolvePeriodRange(
            preset = CsvPeriodPreset.YEAR_1,
            customStartMillis = null,
            customEndMillis = null,
            nowMillis = nowMillis,
            zoneId = utc
        )
        assertEquals(LocalDate.of(2025, 12, 11), s1y)
        assertEquals(LocalDate.of(2026, 12, 10), e1y)
    }
}
