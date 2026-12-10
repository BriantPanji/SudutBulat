package com.sudutcorp.sudutbulat.feature.outlet

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.DeliveryMethod
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.feature.owner.DamagedSummaryItemUi
import com.sudutcorp.sudutbulat.feature.owner.ReportDamagedLineUi
import com.sudutcorp.sudutbulat.feature.owner.ReportExpenseLineUi
import com.sudutcorp.sudutbulat.feature.owner.ReportProductLineUi

data class OutletDistributionItemUi(
    val id: String,
    val materialId: String,
    val materialName: String,
    val unitLabel: String,
    val quantitySent: Int,
    val quantityReceived: Int?,
    val note: String? = null
)

data class OutletDistributionUi(
    val id: String,
    val status: DistributionStatus,
    val type: DistributionType = DistributionType.ROUTINE,
    val deliveryMethod: DeliveryMethod = DeliveryMethod.WAREHOUSE_COURIER,
    val timeLabel: String,
    val isToday: Boolean = false,
    val createdAtMillis: Long = 0L,
    val createdByName: String = "",
    val confirmedByName: String? = null,
    val sentTimeLabel: String? = null,
    val arrivedTimeLabel: String? = null,
    val confirmedTimeLabel: String? = null,
    val note: String?,
    val confirmationNote: String?,
    val receiptPhotoUrl: String? = null,
    val items: List<OutletDistributionItemUi>,
    val totalSent: Int,
    val totalReceived: Int? = null
)

enum class OutletStockFilter(val label: String) {
    ALL("Semua"),
    NEED_CONFIRM("Perlu Konfirmasi"),
    REQUEST("Permintaan"),
    DONE("Selesai")
}

data class DraftExpenseEntry(
    val id: String,
    val category: ExpenseCategory,
    val amount: Long,
    val note: String
)

data class DraftDamagedEntry(
    val id: String,
    val materialId: String,
    val materialName: String,
    val quantity: Int,
    val note: String
)

data class StockRequestFormState(
    val itemQuantities: Map<String, String> = emptyMap(),
    val note: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

enum class OutletReportTabMode(val label: String) {
    SUMMARY("Ringkasan"),
    HISTORY("Riwayat Laporan")
}

enum class OutletReportHistoryFilter(val label: String) {
    ALL("Semua"),
    EDITABLE("Bisa Diedit (≤3 Hari)"),
    DAYS_7("7 Hari"),
    DAYS_30("30 Hari"),
    MONTHS_3("3 Bulan"),
    MONTHS_6("6 Bulan"),
    YEAR_1("1 Tahun"),
    CUSTOM("Custom")
}

data class ReportDateCandidateUi(
    val timestamp: Timestamp,
    val dayKey: String,
    val label: String,
    val shortLabel: String,
    val daysAgo: Int,
    val hasExistingReport: Boolean
)

data class OutletReportHistoryItemUi(
    val id: String,
    val date: Timestamp,
    val dateMillis: Long,
    val dateLabel: String,
    val fullDateLabel: String,
    val timeLabel: String,
    val daysAgo: Int,
    val createdById: String,
    val createdByName: String,
    val createdByInitials: String,
    val cashRevenue: Long,
    val qrisRevenue: Long,
    val totalRevenue: Long,
    val totalSold: Int,
    val totalExpense: Long,
    val damagedCount: Int,
    val netDeposit: Long,
    val isEditable: Boolean,
    val reviewStatus: ReportReviewStatus = ReportReviewStatus.PENDING,
    val reviewNote: String? = null,
    val reviewedAtLabel: String? = null,
    val productLines: List<ReportProductLineUi> = emptyList(),
    val expenseLines: List<ReportExpenseLineUi> = emptyList(),
    val damagedLines: List<ReportDamagedLineUi> = emptyList()
)

data class OutletReportPeriodSummaryUi(
    val periodLabel: String = "7 hari",
    val dateRangeText: String = "",
    val reportCount: Int = 0,
    val netRevenueText: String = "Rp0",
    val deltaText: String = "Periode berjalan",
    val isPositiveDelta: Boolean = true,
    val totalSalesValueText: String = "Rp0",
    val totalProductsSoldText: String = "0 pcs terjual",
    val cashSalesText: String = "Rp0",
    val qrisSalesText: String = "Rp0",
    val gasExpenseText: String = "Rp0",
    val plasticExpenseText: String = "Rp0",
    val otherExpenseText: String = "Rp0",
    val operationalCostValueText: String = "Rp0",
    val operationalCostPercentText: String = "0% dari omzet",
    val estimatedProfitValueText: String = "Rp0",
    val trendBars: List<Pair<String, Float>> = emptyList(),
    val damagedItems: List<DamagedSummaryItemUi> = emptyList()
)

data class DailyReportFormState(
    val isFormVisible: Boolean = false,
    val selectedCreateDate: Timestamp? = null,
    val editingReportId: String? = null,
    val editingReportDate: Timestamp? = null,
    val pendingDuplicateReport: DailyReport? = null,
    val isLoadingExisting: Boolean = false,
    val productQuantities: Map<String, String> = emptyMap(),
    val cashRevenueInput: String = "",
    val qrisRevenueInput: String = "",
    val expenses: List<DraftExpenseEntry> = emptyList(),
    val damagedMaterials: List<DraftDamagedEntry> = emptyList(),
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class OutletDashboardMetrics(
    val todayDateLabel: String = "",
    val hasTodayReport: Boolean = false,
    val todayReportTimeLabel: String? = null,
    val todayRevenue: Long = 0L,
    val todayCashRevenue: Long = 0L,
    val todayQrisRevenue: Long = 0L,
    val todaySoldPieces: Int = 0,
    val dailyTarget: Long = 2_000_000L,
    val targetProgress: Float = 0f,
    val targetPercent: Int = 0,
    val lastReportDateLabel: String? = null,
    val lastReportRevenue: Long = 0L,
    val lastReportSold: Int = 0,
    val pendingConfirmCount: Int = 0,
    val arrivedPendingCount: Int = 0,
    val pendingRequestCount: Int = 0,
    val todayReceivedUnits: Int = 0,
    val morningRoutineStatusLabel: String = "Belum dikirim Gudang"
)

data class OutletUiState(
    val staffName: String = "Staf Outlet",
    val assignedOutlet: Outlet? = null,
    val activeMaterials: List<Material> = emptyList(),
    val activeProducts: List<Product> = emptyList(),
    val distributions: List<OutletDistributionUi> = emptyList(),
    val arrivedDistributions: List<OutletDistributionUi> = emptyList(),
    val pendingConfirmDistributionId: String? = null,
    val recentReports: List<DailyReport> = emptyList(),
    val reportHistoryItems: List<OutletReportHistoryItemUi> = emptyList(),
    val rejectedReports: List<OutletReportHistoryItemUi> = emptyList(),
    val reportDateCandidates: List<ReportDateCandidateUi> = emptyList(),
    val reportTabMode: OutletReportTabMode = OutletReportTabMode.SUMMARY,
    val selectedReportPeriod: String = "7 Hari",
    val customReportStartMillis: Long? = null,
    val customReportEndMillis: Long? = null,
    val reportPeriodSummary: OutletReportPeriodSummaryUi = OutletReportPeriodSummaryUi(),
    val todayReport: DailyReport? = null,
    val dashboardMetrics: OutletDashboardMetrics = OutletDashboardMetrics(),
    val selectedStockFilter: OutletStockFilter = OutletStockFilter.ALL,
    val showStockRequestSheet: Boolean = false,
    val requestForm: StockRequestFormState = StockRequestFormState(),
    val reportForm: DailyReportFormState = DailyReportFormState(),
    val isActionLoading: Boolean = false,
    val isUpdatingOutletPhoto: Boolean = false,
    val backendError: String? = null,
    // raw caches
    val rawOutlets: List<Outlet> = emptyList(),
    val rawUsers: List<User> = emptyList(),
    val rawMaterials: List<Material> = emptyList(),
    val rawProducts: List<Product> = emptyList(),
    val rawDistributions: List<MaterialDistribution> = emptyList(),
    val rawReports: List<DailyReport> = emptyList(),
    val rawReportProducts: List<DailyReportProduct> = emptyList(),
    val rawReportExpenses: List<DailyReportExpense> = emptyList(),
    val rawReportDamaged: List<DailyReportDamagedMaterial> = emptyList()
)

sealed interface OutletUiEvent {
    data object ToggleAssignedOutletOpen : OutletUiEvent
    data class UpdateAssignedOutletPhoto(val jpegBytes: ByteArray) : OutletUiEvent
    data object RemoveAssignedOutletPhoto : OutletUiEvent
    data class ConfirmDistribution(
        val distributionId: String,
        val receivedByItemId: Map<String, Int>,
        val note: String,
        val receiptPhotoBytes: ByteArray? = null
    ) : OutletUiEvent {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ConfirmDistribution) return false
            val bytesEqual = (receiptPhotoBytes == null && other.receiptPhotoBytes == null) ||
                (receiptPhotoBytes != null && other.receiptPhotoBytes != null && receiptPhotoBytes.contentEquals(other.receiptPhotoBytes))
            return distributionId == other.distributionId &&
                receivedByItemId == other.receivedByItemId &&
                note == other.note &&
                bytesEqual
        }

        override fun hashCode(): Int {
            var result = distributionId.hashCode()
            result = 31 * result + receivedByItemId.hashCode()
            result = 31 * result + note.hashCode()
            result = 31 * result + (receiptPhotoBytes?.contentHashCode() ?: 0)
            return result
        }
    }

    data class SelectStockFilter(val filter: OutletStockFilter) : OutletUiEvent
    data class OpenConfirmDistribution(val distributionId: String?) : OutletUiEvent
    data class SetStockRequestSheetVisible(val visible: Boolean) : OutletUiEvent
    data object ResetStockRequestForm : OutletUiEvent
    data class UpdateRequestQty(val materialId: String, val qtyInput: String) : OutletUiEvent
    data class UpdateRequestNote(val note: String) : OutletUiEvent
    data object SubmitStockRequest : OutletUiEvent
    data class CancelStockRequest(val distributionId: String) : OutletUiEvent

    data class SelectReportTab(val tab: OutletReportTabMode) : OutletUiEvent
    data class SelectReportSummaryPeriod(val period: String) : OutletUiEvent
    data class SelectReportSummaryCustomRange(val startMillis: Long?, val endMillis: Long?) : OutletUiEvent
    data class OpenCreateDailyReport(val preferredDate: Timestamp? = null) : OutletUiEvent
    data class SelectCreateReportDate(val date: Timestamp) : OutletUiEvent
    data object CloseDailyReportForm : OutletUiEvent
    data class UpdateProductQty(val productId: String, val qtyInput: String) : OutletUiEvent
    data class UpdateCashRevenue(val input: String) : OutletUiEvent
    data class UpdateQrisRevenue(val input: String) : OutletUiEvent
    data class AddDraftExpense(val category: ExpenseCategory, val amount: Long, val note: String) : OutletUiEvent
    data class RemoveDraftExpense(val id: String) : OutletUiEvent
    data class AddDraftDamaged(val materialId: String, val quantity: Int, val note: String) : OutletUiEvent
    data class RemoveDraftDamaged(val id: String) : OutletUiEvent
    data object SubmitDailyReport : OutletUiEvent
    data class ConfirmOverwriteDuplicateReport(val reportId: String) : OutletUiEvent
    data class LoadExistingReportForEdit(val reportId: String) : OutletUiEvent
    data object DismissDuplicateReportAlert : OutletUiEvent
    data object CancelEditDailyReport : OutletUiEvent
}

sealed interface OutletUiEffect {
    data class ShowSnackbar(val message: String) : OutletUiEffect
    data object StockRequestSaved : OutletUiEffect
    data object StockRequestCancelled : OutletUiEffect
    data object DistributionConfirmed : OutletUiEffect
    data object DailyReportSaved : OutletUiEffect
}
