package com.sudutcorp.sudutbulat.feature.aichat

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.MaterialDistributionItem
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ProductSaleType
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AiAnalyticsEngineTest {

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 12, 7) // Monday
    private val engine = AiAnalyticsEngine(todayProvider = { today }, zoneId = zone)

    private fun ts(date: LocalDate): Timestamp {
        val instant = date.atStartOfDay(zone).toInstant()
        return Timestamp(instant.epochSecond, 0)
    }

    private fun sampleSnapshot(): AiBusinessSnapshot {
        val outlets = listOf(
            Outlet(id = "out-1", name = "Outlet Dipatiukur", dailyTarget = 1_000_000L),
            Outlet(id = "out-2", name = "Outlet Dago", dailyTarget = 1_000_000L)
        )
        val materials = listOf(
            Material(id = "mat-ori", name = "Tahu Original Mentah", cost = 500L),
            Material(id = "mat-keju", name = "Tahu Keju Mentah", cost = 2_000L)
        )
        val products = listOf(
            Product(id = "prod-ori", name = "Tahu Original Paket 5", price = 10_000L, saleType = ProductSaleType.BUNGKUS, pcsPerPack = 5),
            Product(id = "prod-keju", name = "Tahu Keju Satuan", price = 3_000L, saleType = ProductSaleType.SATUAN, pcsPerPack = 1)
        )
        val reports = listOf(
            // Saturday (weekend)
            DailyReport(id = "rep-1", outletId = "out-1", date = ts(LocalDate.of(2026, 12, 5)), cashRevenue = 800_000L, qrisRevenue = 400_000L, totalSold = 120, reviewStatus = ReportReviewStatus.APPROVED),
            // Friday (weekday)
            DailyReport(id = "rep-2", outletId = "out-1", date = ts(LocalDate.of(2026, 12, 4)), cashRevenue = 500_000L, qrisRevenue = 300_000L, totalSold = 80, reviewStatus = ReportReviewStatus.PENDING),
            // Rejected report — MUST be excluded
            DailyReport(id = "rep-rej", outletId = "out-2", date = ts(LocalDate.of(2026, 12, 6)), cashRevenue = 9_999_000L, qrisRevenue = 0L, totalSold = 999, reviewStatus = ReportReviewStatus.REJECTED),
            // Outlet 2 valid report
            DailyReport(id = "rep-3", outletId = "out-2", date = ts(LocalDate.of(2026, 12, 6)), cashRevenue = 300_000L, qrisRevenue = 100_000L, totalSold = 40, reviewStatus = ReportReviewStatus.APPROVED)
        )
        val reportProducts = listOf(
            DailyReportProduct(id = "rp-1", dailyReportId = "rep-1", productId = "prod-ori", quantity = 100, price = 10_000L),
            DailyReportProduct(id = "rp-2", dailyReportId = "rep-3", productId = "prod-keju", quantity = 30, price = 3_000L),
            DailyReportProduct(id = "rp-rej", dailyReportId = "rep-rej", productId = "prod-keju", quantity = 500, price = 3_000L)
        )
        val expenses = listOf(
            DailyReportExpense(id = "exp-1", dailyReportId = "rep-1", category = ExpenseCategory.GAS, amount = 50_000L),
            DailyReportExpense(id = "exp-rej", dailyReportId = "rep-rej", category = ExpenseCategory.OTHER, amount = 500_000L)
        )
        val damaged = listOf(
            DailyReportDamagedMaterial(id = "dmg-1", dailyReportId = "rep-3", materialId = "mat-keju", quantity = 20, note = "Basi"),
            DailyReportDamagedMaterial(id = "dmg-rej", dailyReportId = "rep-rej", materialId = "mat-ori", quantity = 999, note = "Ignored")
        )
        val distributions = listOf(
            MaterialDistribution(
                id = "dist-1",
                outletId = "out-1",
                status = DistributionStatus.RECEIVED,
                type = DistributionType.ADDITIONAL,
                createdAt = ts(LocalDate.of(2026, 12, 5)),
                items = listOf(MaterialDistributionItem(materialId = "mat-ori", quantitySent = 200, quantityReceived = 200))
            )
        )
        return AiBusinessSnapshot(outlets, materials, products, reports, reportProducts, expenses, damaged, distributions)
    }

    @Test
    fun salesSummary_excludesRejectedReportsAndComputesTotalsAccurately() {
        val result = engine.getSalesAndRevenueSummary(sampleSnapshot(), daysLookback = 30)
        val json = result.payload

        assertEquals(2_400_000L, json["total_revenue_rp"]!!.jsonPrimitive.long)
        assertEquals(50_000L, json["total_expenses_rp"]!!.jsonPrimitive.long)
        assertEquals(240, json["total_items_sold"]!!.jsonPrimitive.int)
        assertEquals(1, json["rejected_report_excluded"]!!.jsonPrimitive.int)
        assertEquals(AiConfidenceLevel.LOW, result.evidence.confidence) // only 3 distinct days
    }

    @Test
    fun productPerformance_ranksHighestToLowestAndComputesEquivalentPcs() {
        val result = engine.getProductPerformance(sampleSnapshot(), daysLookback = 30)
        val ranked = result.payload["products_ranked_desc"]!!.jsonArray

        assertEquals(2, ranked.size)
        assertEquals("Tahu Original Paket 5", ranked[0].jsonObject["product_name"]!!.jsonPrimitive.content)
        assertEquals(500, ranked[0].jsonObject["equivalent_pcs"]!!.jsonPrimitive.int)
        assertEquals("Tahu Keju Satuan", ranked[1].jsonObject["product_name"]!!.jsonPrimitive.content)
        assertEquals(90_000L, ranked[1].jsonObject["revenue_rp"]!!.jsonPrimitive.long)
    }

    @Test
    fun damagedMaterials_handlesZeroReceivedWithoutDivideByZero() {
        val result = engine.getDamagedMaterialsAnalysis(sampleSnapshot(), daysLookback = 30)
        val ranked = result.payload["damaged_materials_ranked"]!!.jsonArray

        assertEquals(1, ranked.size)
        assertEquals(40_000L, result.payload["total_estimated_loss_rp"]!!.jsonPrimitive.long)
        assertTrue(ranked[0].jsonObject["damage_rate_percent"]!!.jsonPrimitive.content.startsWith("null"))
    }

    @Test
    fun supplyRecommendations_countsAdditionalRequestsPerOutlet() {
        val result = engine.getOutletSupplyRecommendations(sampleSnapshot(), daysLookback = 30)
        assertEquals(1, result.payload["total_additional_stock_requests"]!!.jsonPrimitive.int)
        val outlets = result.payload["outlets"]!!.jsonArray
        assertEquals("Outlet Dipatiukur", outlets[0].jsonObject["outlet_name"]!!.jsonPrimitive.content)
    }

    @Test
    fun eventAnalysis_flagsMissingHistoricalEventDataAndCapsConfidenceLow() {
        val result = engine.getEventAndPeakDayAnalysis(sampleSnapshot(), eventName = "Lebaran", daysLookback = 60)
        assertFalse(result.payload["has_historical_event_data"]!!.jsonPrimitive.boolean)
        assertEquals(AiConfidenceLevel.LOW, result.evidence.confidence)
    }

    @Test
    fun salesSummary_filtersSpecificDateRangeAndBreaksDownExpensesByCategory() {
        val result = engine.getSalesAndRevenueSummary(
            snapshot = sampleSnapshot(),
            startDateStr = "2026-12-05",
            endDateStr = "2026-12-05"
        )
        val json = result.payload

        // Only rep-1 (Dec 5) should match
        assertEquals(1_200_000L, json["total_revenue_rp"]!!.jsonPrimitive.long)
        assertEquals(50_000L, json["total_expenses_rp"]!!.jsonPrimitive.long)
        val categories = json["expenses_by_category"]!!.jsonArray
        assertEquals(1, categories.size)
        assertEquals("GAS", categories[0].jsonObject["category"]!!.jsonPrimitive.content)
        assertEquals(100, categories[0].jsonObject["share_percent"]!!.jsonPrimitive.int)
    }

    @Test
    fun mergeEvidences_combinesMetricsAndTakesLowestConfidence() {
        val ev1 = AiEvidenceCardUi(
            periodLabel = "30 Hari Terakhir",
            outletScope = "Semua Outlet (2)",
            confidence = AiConfidenceLevel.HIGH,
            metrics = listOf(
                AiEvidenceMetricUi("Produk Terlaris", "Original"),
                AiEvidenceMetricUi("Omzet Terendah", "Keju")
            ),
            note = "Catatan A."
        )
        val ev2 = AiEvidenceCardUi(
            periodLabel = "30 Hari Terakhir",
            outletScope = "Semua Outlet (2)",
            confidence = AiConfidenceLevel.LOW,
            metrics = listOf(
                AiEvidenceMetricUi("Total Kerugian Rusak", "Rp 40.000"),
                AiEvidenceMetricUi("Bahan Rugi Tertinggi", "Keju")
            ),
            note = "Catatan B."
        )

        val merged = GeminiAiChatClient.mergeEvidences(listOf(ev1, ev2))!!
        assertEquals(AiConfidenceLevel.LOW, merged.confidence)
        assertEquals(4, merged.metrics.size)
        assertEquals("30 Hari Terakhir", merged.periodLabel)
        assertTrue(merged.note!!.contains("Catatan A.") && merged.note!!.contains("Catatan B."))
    }
}
