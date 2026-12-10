package com.sudutcorp.sudutbulat.feature.aichat

import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.ProductRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

data class AiBusinessSnapshot(
    val outlets: List<Outlet>,
    val materials: List<Material>,
    val products: List<Product>,
    val reports: List<DailyReport>,
    val reportProducts: List<DailyReportProduct>,
    val expenses: List<DailyReportExpense>,
    val damagedMaterials: List<DailyReportDamagedMaterial>,
    val distributions: List<MaterialDistribution>
)

data class AiToolExecutionResult(
    val toolName: String,
    val payload: JsonObject,
    val evidence: AiEvidenceCardUi
)

interface BusinessSnapshotProvider {
    suspend fun getSnapshot(): AiBusinessSnapshot
    fun invalidateCache() {}
}

class FirestoreBusinessSnapshotProvider(
    private val outletRepository: OutletRepository,
    private val materialRepository: MaterialRepository,
    private val productRepository: ProductRepository,
    private val dailyReportRepository: DailyReportRepository,
    private val distributionRepository: MaterialDistributionRepository,
    private val cacheTtlMs: Long = 5 * 60 * 1000L,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) : BusinessSnapshotProvider {

    private val mutex = Mutex()
    @Volatile
    private var cached: AiBusinessSnapshot? = null
    @Volatile
    private var cachedAtMs: Long = 0L

    override fun invalidateCache() {
        cached = null
        cachedAtMs = 0L
    }

    override suspend fun getSnapshot(): AiBusinessSnapshot = mutex.withLock {
        val existing = cached
        if (existing != null && (nowMs() - cachedAtMs) < cacheTtlMs) {
            return@withLock existing
        }
        val fresh = coroutineScope {
            val outlets = async { outletRepository.getOutlets().getOrDefault(emptyList()) }
            val materials = async { materialRepository.getMaterials().getOrDefault(emptyList()) }
            val products = async { productRepository.getProducts().getOrDefault(emptyList()) }
            val reports = async { dailyReportRepository.getDailyReports().getOrDefault(emptyList()) }
            val reportProducts = async { runCatching { dailyReportRepository.getAllReportProductsFlow().first() }.getOrDefault(emptyList()) }
            val expenses = async { runCatching { dailyReportRepository.getAllExpensesFlow().first() }.getOrDefault(emptyList()) }
            val damaged = async { runCatching { dailyReportRepository.getAllDamagedMaterialsFlow().first() }.getOrDefault(emptyList()) }
            val distributions = async { distributionRepository.getDistributions().getOrDefault(emptyList()) }

            AiBusinessSnapshot(
                outlets = outlets.await(),
                materials = materials.await(),
                products = products.await(),
                reports = reports.await(),
                reportProducts = reportProducts.await(),
                expenses = expenses.await(),
                damagedMaterials = damaged.await(),
                distributions = distributions.await()
            )
        }
        cached = fresh
        cachedAtMs = nowMs()
        fresh
    }
}

/**
 * Pure deterministic analytics engine over [AiBusinessSnapshot].
 * All sums, percentages, rankings, and confidence scores are computed here in Kotlin
 * so the LLM never invents or calculates business numbers itself.
 */
class AiAnalyticsEngine(
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val zoneId: ZoneId = ZoneId.systemDefault()
) {

    private val idLocale: Locale = Locale.forLanguageTag("id-ID")
    private val rangeStartFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM", idLocale)
    private val rangeFullFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale)

    suspend fun executeTool(
        toolName: String,
        args: JsonObject,
        snapshot: AiBusinessSnapshot
    ): AiToolExecutionResult = withContext(Dispatchers.Default) {
        val days = (args["days_lookback"]?.toString()?.trim('"')?.toIntOrNull() ?: 30).coerceIn(1, 180)
        val startDate = args.cleanString("start_date")
        val endDate = args.cleanString("end_date")
        val outletQuery = args.cleanString("outlet_query")
        val eventName = args.cleanString("event_name")

        when (toolName) {
            TOOL_SALES_SUMMARY -> getSalesAndRevenueSummary(snapshot, days, outletQuery, startDate, endDate)
            TOOL_PRODUCT_PERFORMANCE -> getProductPerformance(snapshot, days, outletQuery, startDate, endDate)
            TOOL_DAMAGED_MATERIALS -> getDamagedMaterialsAnalysis(snapshot, days, outletQuery, startDate, endDate)
            TOOL_SUPPLY_RECOMMENDATIONS -> getOutletSupplyRecommendations(snapshot, days, outletQuery, startDate, endDate)
            TOOL_EVENT_PEAK_ANALYSIS -> getEventAndPeakDayAnalysis(
                snapshot = snapshot,
                eventName = eventName,
                daysLookback = days.coerceAtLeast(30),
                outletQuery = outletQuery,
                startDateStr = startDate,
                endDateStr = endDate
            )
            else -> getSalesAndRevenueSummary(snapshot, days, outletQuery, startDate, endDate)
        }
    }

    fun getSalesAndRevenueSummary(
        snapshot: AiBusinessSnapshot,
        daysLookback: Int = 30,
        outletQuery: String? = null,
        startDateStr: String? = null,
        endDateStr: String? = null
    ): AiToolExecutionResult {
        val range = resolveDateRange(daysLookback, startDateStr, endDateStr)
        val scopedOutlets = resolveOutlets(snapshot.outlets, outletQuery)
        val outletIds = scopedOutlets.map { it.id }.toSet()
        val outletById = snapshot.outlets.associateBy { it.id }

        val periodReports = filterReports(snapshot.reports, range, outletIds)
        val rejectedCount = periodReports.count { it.reviewStatus == ReportReviewStatus.REJECTED }
        val validReports = periodReports.filter { it.reviewStatus != ReportReviewStatus.REJECTED }
        val reportById = validReports.associateBy { it.id }

        val totalCash = validReports.sumOf { it.cashRevenue }
        val totalQris = validReports.sumOf { it.qrisRevenue }
        val totalRevenue = totalCash + totalQris
        val totalSold = validReports.sumOf { it.totalSold }

        val validExpenses = snapshot.expenses.filter { it.dailyReportId != null && it.dailyReportId in reportById }
        val totalExpenses = validExpenses.sumOf { it.amount }

        val expensesByCategory = validExpenses
            .groupBy { it.category }
            .map { (category, rows) ->
                val amount = rows.sumOf { it.amount }
                val sharePct = if (totalExpenses > 0L) ((amount * 100.0) / totalExpenses).roundToInt() else 0
                Triple(category.name, amount, sharePct)
            }
            .sortedByDescending { it.second }

        val expensesByOutlet = validReports.groupBy { it.outletId }.map { (oid, reps) ->
            val repIds = reps.map { it.id }.toSet()
            val outletExp = validExpenses.filter { it.dailyReportId in repIds }
            val expSum = outletExp.sumOf { it.amount }
            val revSum = reps.sumOf { it.totalRevenue }
            val ratioPct = if (revSum > 0L) ((expSum * 1000.0) / revSum).roundToInt() / 10.0 else null
            val topCat = outletExp.groupBy { it.category }
                .maxByOrNull { (_, rows) -> rows.sumOf { it.amount } }
                ?.key?.name
            OutletExpenseRow(
                outletName = outletById[oid]?.name ?: oid,
                expenseRp = expSum,
                expenseRatioPct = ratioPct,
                topCategory = topCat
            )
        }.sortedByDescending { it.expenseRp }

        val distinctDays = validReports.map { it.date.toLocalDate(zoneId) }.distinct().size
        val confidence = confidenceForDays(distinctDays)
        val scopeLabel = scopeLabel(scopedOutlets, outletQuery)

        val perOutlet = validReports.groupBy { it.outletId }.map { (id, reps) ->
            val outlet = outletById[id]
            val rev = reps.sumOf { it.totalRevenue }
            val avgDaily = if (reps.isEmpty()) 0L else rev / reps.size
            val targetPct = if (outlet != null && outlet.dailyTarget > 0L) {
                ((avgDaily.toDouble() / outlet.dailyTarget) * 100.0).roundToInt()
            } else null
            Triple(outlet?.name ?: id, rev, targetPct)
        }.sortedByDescending { it.second }

        val topOutlet = perOutlet.firstOrNull()
        val cashPct = if (totalRevenue > 0L) ((totalCash * 100.0) / totalRevenue).roundToInt() else 0
        val qrisPct = if (totalRevenue > 0L) 100 - cashPct else 0

        val payload = buildJsonObject {
            put("period_start", range.start.toString())
            put("period_end", range.end.toString())
            put("period_days", range.dayCount)
            put("outlet_scope", scopeLabel)
            put("valid_report_count", validReports.size)
            put("rejected_report_excluded", rejectedCount)
            put("distinct_days_with_data", distinctDays)
            put("confidence", confidence.name)
            put("total_revenue_rp", totalRevenue)
            put("cash_revenue_rp", totalCash)
            put("qris_revenue_rp", totalQris)
            put("cash_percent", cashPct)
            put("qris_percent", qrisPct)
            put("total_items_sold", totalSold)
            put("total_expenses_rp", totalExpenses)
            put("net_after_expenses_rp", totalRevenue - totalExpenses)
            put("expenses_by_category", buildJsonArray {
                expensesByCategory.forEach { (cat, amount, sharePct) ->
                    add(buildJsonObject {
                        put("category", cat)
                        put("amount_rp", amount)
                        put("share_percent", sharePct)
                    })
                }
            })
            put("expenses_by_outlet", buildJsonArray {
                expensesByOutlet.forEach { row ->
                    add(buildJsonObject {
                        put("outlet_name", row.outletName)
                        put("expense_rp", row.expenseRp)
                        if (row.expenseRatioPct != null) put("expense_ratio_to_revenue_percent", row.expenseRatioPct)
                        if (row.topCategory != null) put("top_category", row.topCategory)
                    })
                }
            })
            put("outlets_breakdown", buildJsonArray {
                perOutlet.forEach { (name, rev, targetPct) ->
                    add(buildJsonObject {
                        put("outlet_name", name)
                        put("revenue_rp", rev)
                        if (targetPct != null) put("avg_target_achievement_percent", targetPct)
                    })
                }
            })
        }

        val topExpCat = expensesByCategory.firstOrNull()
        val expenseMetricValue = if (topExpCat != null && totalExpenses > 0L) {
            "${formatRupiahCompact(totalExpenses)} (${topExpCat.first} ${topExpCat.third}%)"
        } else {
            formatRupiahCompact(totalExpenses)
        }

        val evidence = AiEvidenceCardUi(
            periodLabel = range.label,
            outletScope = scopeLabel,
            confidence = confidence,
            metrics = listOf(
                AiEvidenceMetricUi("Total Omzet", formatRupiahCompact(totalRevenue)),
                AiEvidenceMetricUi("Terjual", "$totalSold pcs"),
                AiEvidenceMetricUi("Pengeluaran", expenseMetricValue),
                AiEvidenceMetricUi(
                    "Outlet Tertinggi",
                    topOutlet?.let { "${it.first} (${formatRupiahCompact(it.second)})" } ?: "Belum ada data"
                )
            ),
            note = if (rejectedCount > 0) {
                "$rejectedCount laporan berstatus REJECTED dikecualikan dari perhitungan."
            } else {
                "Dihitung dari ${validReports.size} laporan ($distinctDays hari data)."
            }
        )
        return AiToolExecutionResult(TOOL_SALES_SUMMARY, payload, evidence)
    }

    fun getProductPerformance(
        snapshot: AiBusinessSnapshot,
        daysLookback: Int = 30,
        outletQuery: String? = null,
        startDateStr: String? = null,
        endDateStr: String? = null
    ): AiToolExecutionResult {
        val range = resolveDateRange(daysLookback, startDateStr, endDateStr)
        val scopedOutlets = resolveOutlets(snapshot.outlets, outletQuery)
        val outletIds = scopedOutlets.map { it.id }.toSet()
        val productById = snapshot.products.associateBy { it.id }

        val validReports = filterReports(snapshot.reports, range, outletIds)
            .filter { it.reviewStatus != ReportReviewStatus.REJECTED }
        val validReportIds = validReports.map { it.id }.toSet()
        val distinctDays = validReports.map { it.date.toLocalDate(zoneId) }.distinct().size
        val confidence = confidenceForDays(distinctDays)
        val scopeLabel = scopeLabel(scopedOutlets, outletQuery)

        val scopedItems = snapshot.reportProducts.filter { it.dailyReportId in validReportIds }
        val totalRev = scopedItems.sumOf { it.subtotal }

        val grouped = scopedItems.groupBy { it.productId }.map { (productId, items) ->
            val product = productById[productId]
            val qty = items.sumOf { it.quantity }
            val pcs = qty * (product?.pcsPerPack ?: 1)
            val rev = items.sumOf { it.subtotal }
            val sharePct = if (totalRev > 0L) ((rev * 100.0) / totalRev).roundToInt() else 0
            ProductPerfRow(
                productId = productId,
                productName = product?.name ?: productId,
                unitQty = qty,
                totalPcs = pcs,
                revenue = rev,
                revenueSharePct = sharePct
            )
        }.sortedByDescending { it.revenue }

        val best = grouped.firstOrNull()
        val lowest = grouped.lastOrNull()

        val payload = buildJsonObject {
            put("period_start", range.start.toString())
            put("period_end", range.end.toString())
            put("period_days", range.dayCount)
            put("outlet_scope", scopeLabel)
            put("distinct_days_with_data", distinctDays)
            put("confidence", confidence.name)
            put("total_product_revenue_rp", totalRev)
            put("schema_note", "Tidak ada pemetaan resep/BOM Product ke Material di Firestore; omzet produk dan kerugian bahan rusak dilaporkan terpisah.")
            put("products_ranked_desc", buildJsonArray {
                grouped.forEach { row ->
                    add(buildJsonObject {
                        put("product_name", row.productName)
                        put("quantity_sold", row.unitQty)
                        put("equivalent_pcs", row.totalPcs)
                        put("revenue_rp", row.revenue)
                        put("revenue_share_percent", row.revenueSharePct)
                    })
                }
            })
        }

        val evidence = AiEvidenceCardUi(
            periodLabel = range.label,
            outletScope = scopeLabel,
            confidence = confidence,
            metrics = listOf(
                AiEvidenceMetricUi("Produk Terlaris", best?.let { "${it.productName} (${formatRupiahCompact(it.revenue)})" } ?: "-"),
                AiEvidenceMetricUi("Omzet Terendah", lowest?.let { "${it.productName} (${formatRupiahCompact(it.revenue)})" } ?: "-"),
                AiEvidenceMetricUi("Total Omzet Produk", formatRupiahCompact(totalRev)),
                AiEvidenceMetricUi("Produk Aktif Terjual", "${grouped.size} produk")
            ),
            note = "Belum ada tabel resep Produk ↔ Bahan di Firestore; gunakan data kerusakan bahan secara terpisah untuk analisis rugi."
        )
        return AiToolExecutionResult(TOOL_PRODUCT_PERFORMANCE, payload, evidence)
    }

    fun getDamagedMaterialsAnalysis(
        snapshot: AiBusinessSnapshot,
        daysLookback: Int = 30,
        outletQuery: String? = null,
        startDateStr: String? = null,
        endDateStr: String? = null
    ): AiToolExecutionResult {
        val range = resolveDateRange(daysLookback, startDateStr, endDateStr)
        val scopedOutlets = resolveOutlets(snapshot.outlets, outletQuery)
        val outletIds = scopedOutlets.map { it.id }.toSet()
        val outletById = snapshot.outlets.associateBy { it.id }
        val materialById = snapshot.materials.associateBy { it.id }

        val validReports = filterReports(snapshot.reports, range, outletIds)
            .filter { it.reviewStatus != ReportReviewStatus.REJECTED }
        val reportById = validReports.associateBy { it.id }
        val distinctDays = validReports.map { it.date.toLocalDate(zoneId) }.distinct().size
        val confidence = confidenceForDays(distinctDays)
        val scopeLabel = scopeLabel(scopedOutlets, outletQuery)

        val damagedInPeriod = snapshot.damagedMaterials.filter { it.dailyReportId in reportById }
        val receivedByMaterial = receivedQtyByMaterial(snapshot.distributions, range, outletIds)

        val byMaterial = damagedInPeriod.groupBy { it.materialId }.map { (materialId, rows) ->
            val mat = materialById[materialId]
            val qty = rows.sumOf { it.quantity }
            val loss = qty.toLong() * (mat?.cost ?: 0L)
            val received = receivedByMaterial[materialId] ?: 0
            val ratePct = if (received > 0) ((qty * 1000.0) / received).roundToInt() / 10.0 else null
            val topNotes = rows.mapNotNull { it.note?.trim()?.takeIf(String::isNotEmpty) }
                .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(2).map { it.key }
            DamagedMaterialRow(
                materialName = mat?.name ?: materialId,
                unit = mat?.unit?.name ?: "PCS",
                damagedQty = qty,
                estimatedLossRp = loss,
                damageRatePct = ratePct,
                topReasons = topNotes
            )
        }.sortedByDescending { it.estimatedLossRp }

        val byOutlet = damagedInPeriod.groupBy { reportById[it.dailyReportId]?.outletId.orEmpty() }
            .map { (oId, rows) ->
                val loss = rows.sumOf { it.quantity.toLong() * (materialById[it.materialId]?.cost ?: 0L) }
                (outletById[oId]?.name ?: oId) to loss
            }.sortedByDescending { it.second }

        val totalLoss = byMaterial.sumOf { it.estimatedLossRp }
        val totalQty = byMaterial.sumOf { it.damagedQty }
        val topMat = byMaterial.firstOrNull()
        val topOutlet = byOutlet.firstOrNull()

        val payload = buildJsonObject {
            put("period_start", range.start.toString())
            put("period_end", range.end.toString())
            put("period_days", range.dayCount)
            put("outlet_scope", scopeLabel)
            put("distinct_days_with_data", distinctDays)
            put("confidence", confidence.name)
            put("total_damaged_quantity", totalQty)
            put("total_estimated_loss_rp", totalLoss)
            put("damaged_materials_ranked", buildJsonArray {
                byMaterial.forEach { row ->
                    add(buildJsonObject {
                        put("material_name", row.materialName)
                        put("unit", row.unit)
                        put("damaged_quantity", row.damagedQty)
                        put("estimated_loss_rp", row.estimatedLossRp)
                        if (row.damageRatePct != null) {
                            put("damage_rate_percent", row.damageRatePct)
                        } else {
                            put("damage_rate_percent", "null (tidak ada data distribusi diterima)")
                        }
                        put("common_reasons", buildJsonArray {
                            row.topReasons.forEach { add(JsonPrimitive(it)) }
                        })
                    })
                }
            })
            put("outlets_by_loss", buildJsonArray {
                byOutlet.forEach { (name, loss) ->
                    add(buildJsonObject {
                        put("outlet_name", name)
                        put("estimated_loss_rp", loss)
                    })
                }
            })
        }

        val evidence = AiEvidenceCardUi(
            periodLabel = range.label,
            outletScope = scopeLabel,
            confidence = confidence,
            metrics = listOf(
                AiEvidenceMetricUi("Total Kerugian Rusak", formatRupiahCompact(totalLoss)),
                AiEvidenceMetricUi("Total Item Rusak", "$totalQty unit"),
                AiEvidenceMetricUi("Bahan Rugi Tertinggi", topMat?.let { "${it.materialName} (${formatRupiahCompact(it.estimatedLossRp)})" } ?: "-"),
                AiEvidenceMetricUi("Outlet Tertinggi", topOutlet?.let { "${it.first} (${formatRupiahCompact(it.second)})" } ?: "-")
            ),
            note = "Kerugian dihitung dari quantity × material.cost pada laporan harian (non-REJECTED)."
        )
        return AiToolExecutionResult(TOOL_DAMAGED_MATERIALS, payload, evidence)
    }

    fun getOutletSupplyRecommendations(
        snapshot: AiBusinessSnapshot,
        daysLookback: Int = 30,
        outletQuery: String? = null,
        startDateStr: String? = null,
        endDateStr: String? = null
    ): AiToolExecutionResult {
        val range = resolveDateRange(daysLookback, startDateStr, endDateStr)
        val scopedOutlets = resolveOutlets(snapshot.outlets, outletQuery)
        val outletIds = scopedOutlets.map { it.id }.toSet()
        val materialById = snapshot.materials.associateBy { it.id }
        val productById = snapshot.products.associateBy { it.id }

        val validReports = filterReports(snapshot.reports, range, outletIds)
            .filter { it.reviewStatus != ReportReviewStatus.REJECTED }
        val recent7Cutoff = range.end.minusDays(6)
        val distinctDays = validReports.map { it.date.toLocalDate(zoneId) }.distinct().size
        val confidence = confidenceForDays(distinctDays)
        val scopeLabel = scopeLabel(scopedOutlets, outletQuery)

        val validDistributions = filterDistributions(snapshot.distributions, range, outletIds)
            .filter { it.status != DistributionStatus.CANCELLED }

        val outletInsights = scopedOutlets.map { outlet ->
            val oReports = validReports.filter { it.outletId == outlet.id }
            val oReportIds = oReports.map { it.id }.toSet()
            val oRecent7Ids = oReports.filter { !it.date.toLocalDate(zoneId).isBefore(recent7Cutoff) }.map { it.id }.toSet()

            val oProducts = snapshot.reportProducts.filter { it.dailyReportId in oReportIds }
            val topProducts = oProducts.groupBy { it.productId }.map { (pid, items) ->
                val totalQty = items.sumOf { it.quantity }
                val avgAll = totalQty.toDouble() / range.dayCount.coerceAtLeast(1)
                val avg7 = items.filter { it.dailyReportId in oRecent7Ids }.sumOf { it.quantity }.toDouble() / 7.0
                val trendPct = if (avgAll > 0.0) (((avg7 - avgAll) / avgAll) * 100.0).roundToInt() else 0
                Triple(productById[pid]?.name ?: pid, totalQty, trendPct)
            }.sortedByDescending { it.second }.take(3)

            val additionalDists = validDistributions.filter {
                it.outletId == outlet.id && it.type == DistributionType.ADDITIONAL
            }
            val topAdditionalMaterials = additionalDists.flatMap { it.items }
                .groupBy { it.materialId }
                .map { (mid, items) -> (materialById[mid]?.name ?: mid) to items.sumOf { it.quantitySent } }
                .sortedByDescending { it.second }.take(3)

            val oDamaged = snapshot.damagedMaterials.filter { it.dailyReportId in oReportIds }
            val totalDamageLoss = oDamaged.sumOf { it.quantity.toLong() * (materialById[it.materialId]?.cost ?: 0L) }

            OutletSupplyInsight(
                outletName = outlet.name,
                additionalRequestCount = additionalDists.size,
                topProducts = topProducts,
                topAdditionalMaterials = topAdditionalMaterials,
                damageLossRp = totalDamageLoss
            )
        }.sortedByDescending { it.additionalRequestCount }

        val totalAdditional = outletInsights.sumOf { it.additionalRequestCount }
        val busiest = outletInsights.firstOrNull()

        val payload = buildJsonObject {
            put("period_start", range.start.toString())
            put("period_end", range.end.toString())
            put("period_days", range.dayCount)
            put("outlet_scope", scopeLabel)
            put("distinct_days_with_data", distinctDays)
            put("confidence", confidence.name)
            put("total_additional_stock_requests", totalAdditional)
            put("outlets", buildJsonArray {
                outletInsights.forEach { o ->
                    add(buildJsonObject {
                        put("outlet_name", o.outletName)
                        put("additional_request_count", o.additionalRequestCount)
                        put("damage_loss_rp", o.damageLossRp)
                        put("top_products_with_7d_vs_period_trend", buildJsonArray {
                            o.topProducts.forEach { (name, qty, trend) ->
                                add(buildJsonObject {
                                    put("product_name", name)
                                    put("total_sold_qty", qty)
                                    put("trend_percent_7d_vs_period", trend)
                                })
                            }
                        })
                        put("most_requested_additional_materials", buildJsonArray {
                            o.topAdditionalMaterials.forEach { (name, qty) ->
                                add(buildJsonObject {
                                    put("material_name", name)
                                    put("additional_qty_sent", qty)
                                })
                            }
                        })
                    })
                }
            })
        }

        val evidence = AiEvidenceCardUi(
            periodLabel = range.label,
            outletScope = scopeLabel,
            confidence = confidence,
            metrics = listOf(
                AiEvidenceMetricUi("Request Tambahan", "$totalAdditional kali"),
                AiEvidenceMetricUi("Outlet Paling Butuh", busiest?.let { "${it.outletName} (${it.additionalRequestCount}x)" } ?: "-"),
                AiEvidenceMetricUi("Hari Data Laporan", "$distinctDays hari"),
                AiEvidenceMetricUi("Outlet Dianalisis", "${outletInsights.size} outlet")
            ),
            note = "Rekomendasi berdasarkan frekuensi request ADDITIONAL, tren 7 hari vs periode, dan kerugian kerusakan."
        )
        return AiToolExecutionResult(TOOL_SUPPLY_RECOMMENDATIONS, payload, evidence)
    }

    fun getEventAndPeakDayAnalysis(
        snapshot: AiBusinessSnapshot,
        eventName: String? = null,
        daysLookback: Int = 60,
        outletQuery: String? = null,
        startDateStr: String? = null,
        endDateStr: String? = null
    ): AiToolExecutionResult {
        val range = resolveDateRange(daysLookback, startDateStr, endDateStr)
        val scopedOutlets = resolveOutlets(snapshot.outlets, outletQuery)
        val outletIds = scopedOutlets.map { it.id }.toSet()
        val outletById = snapshot.outlets.associateBy { it.id }
        val productById = snapshot.products.associateBy { it.id }

        val validReports = filterReports(snapshot.reports, range, outletIds)
            .filter { it.reviewStatus != ReportReviewStatus.REJECTED }
        val distinctDays = validReports.map { it.date.toLocalDate(zoneId) }.distinct().size
        val scopeLabel = scopeLabel(scopedOutlets, outletQuery)

        val weekendReports = validReports.filter {
            val dow = it.date.toLocalDate(zoneId).dayOfWeek
            dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY
        }
        val weekdayReports = validReports.filter {
            val dow = it.date.toLocalDate(zoneId).dayOfWeek
            dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY
        }

        val avgWeekendRev = if (weekendReports.isNotEmpty()) weekendReports.sumOf { it.totalRevenue } / weekendReports.size else 0L
        val avgWeekdayRev = if (weekdayReports.isNotEmpty()) weekdayReports.sumOf { it.totalRevenue } / weekdayReports.size else 0L
        val weekendLiftPct = if (avgWeekdayRev > 0L) {
            (((avgWeekendRev - avgWeekdayRev).toDouble() / avgWeekdayRev) * 100.0).roundToInt()
        } else null

        val weekendReportIds = weekendReports.map { it.id }.toSet()
        val topWeekendProducts = snapshot.reportProducts
            .filter { it.dailyReportId in weekendReportIds }
            .groupBy { it.productId }
            .map { (pid, items) -> (productById[pid]?.name ?: pid) to items.sumOf { it.quantity } }
            .sortedByDescending { it.second }
            .take(5)

        val perOutletWeekendTop = weekendReports.groupBy { it.outletId }.map { (oid, reps) ->
            val ids = reps.map { it.id }.toSet()
            val topProd = snapshot.reportProducts.filter { it.dailyReportId in ids }
                .groupBy { it.productId }
                .maxByOrNull { (_, items) -> items.sumOf { it.quantity } }
            (outletById[oid]?.name ?: oid) to (topProd?.let { (pid, items) -> "${productById[pid]?.name ?: pid} (${items.sumOf { it.quantity }})" } ?: "-")
        }

        val hasHistoricalEventData = false
        val confidence = if (!eventName.isNullOrBlank()) AiConfidenceLevel.LOW else confidenceForDays(distinctDays)

        val payload = buildJsonObject {
            put("requested_event", eventName ?: "Akhir Pekan / Hari Ramai")
            put("has_historical_event_data", hasHistoricalEventData)
            put("period_start", range.start.toString())
            put("period_end", range.end.toString())
            put("period_days", range.dayCount)
            put("outlet_scope", scopeLabel)
            put("distinct_days_with_data", distinctDays)
            put("confidence", confidence.name)
            put("avg_weekday_revenue_per_report_rp", avgWeekdayRev)
            put("avg_weekend_revenue_per_report_rp", avgWeekendRev)
            if (weekendLiftPct != null) put("weekend_lift_percent", weekendLiftPct)
            put("top_products_on_weekend", buildJsonArray {
                topWeekendProducts.forEach { (name, qty) ->
                    add(buildJsonObject {
                        put("product_name", name)
                        put("weekend_qty_sold", qty)
                    })
                }
            })
            put("top_weekend_product_per_outlet", buildJsonArray {
                perOutletWeekendTop.forEach { (outletName, prodSummary) ->
                    add(buildJsonObject {
                        put("outlet_name", outletName)
                        put("top_product", prodSummary)
                    })
                }
            })
        }

        val evidence = AiEvidenceCardUi(
            periodLabel = range.label,
            outletScope = scopeLabel,
            confidence = confidence,
            metrics = listOf(
                AiEvidenceMetricUi("Rata-rata Weekday", formatRupiahCompact(avgWeekdayRev)),
                AiEvidenceMetricUi("Rata-rata Weekend", formatRupiahCompact(avgWeekendRev)),
                AiEvidenceMetricUi("Lonjakan Weekend", weekendLiftPct?.let { "${if (it >= 0) "+" else ""}$it%" } ?: "Data kurang"),
                AiEvidenceMetricUi("Data Event Khusus", "Belum Tersedia")
            ),
            note = "Firestore belum menyimpan tag historis event khusus; analisis menggunakan pola hari ramai (Sabtu–Minggu) terdekat."
        )
        return AiToolExecutionResult(TOOL_EVENT_PEAK_ANALYSIS, payload, evidence)
    }

    private fun resolveDateRange(
        daysLookback: Int,
        startDateStr: String?,
        endDateStr: String?
    ): DateRange {
        val today = todayProvider()
        val parsedStart = startDateStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val parsedEnd = endDateStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        if (parsedStart != null || parsedEnd != null) {
            val rawEnd = parsedEnd ?: today
            val rawStart = parsedStart ?: rawEnd.minusDays((daysLookback - 1).toLong().coerceAtLeast(0L))
            val (orderedStart, orderedEnd) = if (rawStart.isAfter(rawEnd)) rawEnd to rawStart else rawStart to rawEnd
            val span = (ChronoUnit.DAYS.between(orderedStart, orderedEnd) + 1).toInt()
            val clampedStart = if (span > 180) orderedEnd.minusDays(179) else orderedStart
            val clampedSpan = (ChronoUnit.DAYS.between(clampedStart, orderedEnd) + 1).toInt()
            val label = if (clampedStart == orderedEnd) {
                orderedEnd.format(rangeFullFmt)
            } else {
                "${clampedStart.format(rangeStartFmt)} – ${orderedEnd.format(rangeFullFmt)}"
            }
            return DateRange(clampedStart, orderedEnd, label, clampedSpan)
        }

        val safeDays = daysLookback.coerceIn(1, 180)
        val start = today.minusDays((safeDays - 1).toLong())
        return DateRange(start, today, "$safeDays Hari Terakhir", safeDays)
    }

    private fun JsonObject.cleanString(key: String): String? =
        this[key]?.toString()?.trim('"')?.trim()?.takeIf { it.isNotEmpty() && it != "null" }

    private fun resolveOutlets(outlets: List<Outlet>, query: String?): List<Outlet> {
        if (query.isNullOrBlank()) return outlets
        val needle = query.trim().lowercase()
        val matched = outlets.filter {
            it.id.equals(needle, ignoreCase = true) || it.name.lowercase().contains(needle)
        }
        return matched.ifEmpty { outlets }
    }

    private fun scopeLabel(scopedOutlets: List<Outlet>, query: String?): String = when {
        scopedOutlets.size == 1 -> scopedOutlets.first().name
        !query.isNullOrBlank() && scopedOutlets.isNotEmpty() -> "${scopedOutlets.size} Outlet cocok"
        else -> "Semua Outlet (${scopedOutlets.size})"
    }

    private fun filterReports(
        reports: List<DailyReport>,
        range: DateRange,
        outletIds: Set<String>
    ): List<DailyReport> = reports.filter { report ->
        val reportDate = report.date.toLocalDate(zoneId)
        (outletIds.isEmpty() || report.outletId in outletIds) &&
            !reportDate.isBefore(range.start) &&
            !reportDate.isAfter(range.end)
    }

    private fun filterDistributions(
        distributions: List<MaterialDistribution>,
        range: DateRange,
        outletIds: Set<String>
    ): List<MaterialDistribution> = distributions.filter { dist ->
        val distDate = dist.createdAt.toLocalDate(zoneId)
        (outletIds.isEmpty() || dist.outletId in outletIds) &&
            !distDate.isBefore(range.start) &&
            !distDate.isAfter(range.end)
    }

    private fun receivedQtyByMaterial(
        distributions: List<MaterialDistribution>,
        range: DateRange,
        outletIds: Set<String>
    ): Map<String, Int> {
        val relevant = filterDistributions(distributions, range, outletIds)
            .filter {
                it.status == DistributionStatus.RECEIVED ||
                    it.status == DistributionStatus.PARTIALLY_RECEIVED
            }
        val totals = mutableMapOf<String, Int>()
        relevant.forEach { dist ->
            dist.items.forEach { item ->
                val qty = item.quantityReceived ?: item.quantitySent
                totals[item.materialId] = (totals[item.materialId] ?: 0) + qty
            }
        }
        return totals
    }

    private fun confidenceForDays(distinctDays: Int): AiConfidenceLevel = when {
        distinctDays >= 30 -> AiConfidenceLevel.HIGH
        distinctDays >= 7 -> AiConfidenceLevel.MEDIUM
        else -> AiConfidenceLevel.LOW
    }

    private fun com.google.firebase.Timestamp.toLocalDate(zone: ZoneId): LocalDate =
        Instant.ofEpochSecond(seconds, nanoseconds.toLong()).atZone(zone).toLocalDate()

    private fun formatRupiahCompact(amount: Long): String {
        val nf = NumberFormat.getIntegerInstance(idLocale)
        return "Rp ${nf.format(amount)}"
    }

    private data class DateRange(
        val start: LocalDate,
        val end: LocalDate,
        val label: String,
        val dayCount: Int
    )

    private data class OutletExpenseRow(
        val outletName: String,
        val expenseRp: Long,
        val expenseRatioPct: Double?,
        val topCategory: String?
    )

    private data class ProductPerfRow(
        val productId: String,
        val productName: String,
        val unitQty: Int,
        val totalPcs: Int,
        val revenue: Long,
        val revenueSharePct: Int
    )

    private data class DamagedMaterialRow(
        val materialName: String,
        val unit: String,
        val damagedQty: Int,
        val estimatedLossRp: Long,
        val damageRatePct: Double?,
        val topReasons: List<String>
    )

    private data class OutletSupplyInsight(
        val outletName: String,
        val additionalRequestCount: Int,
        val topProducts: List<Triple<String, Int, Int>>,
        val topAdditionalMaterials: List<Pair<String, Int>>,
        val damageLossRp: Long
    )

    companion object {
        const val TOOL_SALES_SUMMARY = "get_sales_and_revenue_summary"
        const val TOOL_PRODUCT_PERFORMANCE = "get_product_performance"
        const val TOOL_DAMAGED_MATERIALS = "get_damaged_materials_analysis"
        const val TOOL_SUPPLY_RECOMMENDATIONS = "get_outlet_supply_recommendations"
        const val TOOL_EVENT_PEAK_ANALYSIS = "get_event_and_peak_day_analysis"
    }
}
