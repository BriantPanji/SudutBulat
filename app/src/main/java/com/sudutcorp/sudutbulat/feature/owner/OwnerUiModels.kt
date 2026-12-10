package com.sudutcorp.sudutbulat.feature.owner

import com.sudutcorp.sudutbulat.core.util.DEFAULT_MEDAN_LAT
import com.sudutcorp.sudutbulat.core.util.DEFAULT_MEDAN_LNG
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.Product
import com.sudutcorp.sudutbulat.data.model.ProductSaleType
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.RoutinePresetItem
import com.sudutcorp.sudutbulat.data.model.UnitType
import com.sudutcorp.sudutbulat.data.model.User

enum class OutletTabMode(val label: String) {
    PERFORMANCE("Performa"),
    OUTLET_LIST("Outlet"),
    STAFF_LIST("Staf")
}

enum class ReportTabMode(val label: String) {
    SUMMARY("Ringkasan"),
    LIST("Daftar Laporan")
}

enum class ReportReviewFilter(val label: String) {
    ALL("Semua Status"),
    NEEDS_REVIEW("Perlu Ditinjau"),
    REJECTED("Ditolak"),
    APPROVED("Disetujui")
}

enum class OutletSortField(val label: String) {
    PROFIT("Keuntungan"),
    NAME("Nama"),
    TARGET("Target")
}

typealias SortDirection = com.sudutcorp.sudutbulat.core.util.SortDirection

enum class CatalogTabMode(val label: String) {
    MATERIAL("Material"),
    PRODUCT("Produk Jual")
}

enum class MaterialSortField(val label: String) {
    NAME("Nama"),
    COST("Harga Modal"),
    UNIT("Satuan")
}

enum class ProductSortField(val label: String) {
    NAME("Nama"),
    PRICE("Harga Jual"),
    STATUS("Status")
}

data class OutletPerformanceUi(
    val id: String,
    val rank: Int,
    val name: String,
    val displayName: String,
    val address: String,
    val latitude: Double = DEFAULT_MEDAN_LAT,
    val longitude: Double = DEFAULT_MEDAN_LNG,
    val coordinateLabel: String,
    val isOpen: Boolean,
    val isActive: Boolean,
    val openTime: String,
    val closeTime: String,
    val dailyTarget: Long,
    val revenue: Long,
    val cashRevenue: Long,
    val qrisRevenue: Long,
    val piecesSold: Int,
    val targetProgress: Float,
    val targetPercentText: String,
    val activeStaffCount: Int,
    val staffIds: List<String>,
    val staffNames: List<String>,
    val expenseTotal: Long,
    val expenseCount: Int,
    val damagedCount: Int,
    val damagedReportCount: Int,
    val netDepositEstimate: Long,
    val routinePreset: List<RoutinePresetItem> = emptyList(),
    val hasTodayReport: Boolean = false,
    val photoUrl: String? = null
)

data class OwnerDashboardMetrics(
    val todayDateLabel: String = "",
    val greetingPrefix: String = "Selamat pagi",
    val todayTotalRevenue: Long = 0L,
    val todayCashRevenue: Long = 0L,
    val todayQrisRevenue: Long = 0L,
    val totalDailyTarget: Long = 0L,
    val targetProgress: Float = 0f,
    val targetPercent: Int = 0,
    val todayDeltaPercentText: String = "Belum ada pembanding kemarin",
    val todayDeltaTrend: Int? = null,
    val activeOutletsCount: Int = 0,
    val openOutletsCount: Int = 0,
    val closedOutletsCount: Int = 0,
    val todayReportedOutletsCount: Int = 0,
    val todayTotalSold: Int = 0,
    val todayTotalExpenses: Long = 0L,
    val todayExpenseTransactionsCount: Int = 0,
    val todayDamagedUnits: Int = 0,
    val todayDamagedEstimatedLoss: Long = 0L,
    val todayNetRevenue: Long = 0L,
    val reviewReportsCount: Int = 0,
    val todayRoutineSentOutletsCount: Int = 0,
    val todayInTransitDistributionsCount: Int = 0,
    val pendingAdditionalRequestsCount: Int = 0,
    val todayDistributionIssueCount: Int = 0
)

data class StaffItemUi(
    val id: String,
    val name: String,
    val initials: String,
    val email: String,
    val role: Role,
    val outletId: String?,
    val outletName: String?,
    val isActive: Boolean,
    val photoUrl: String? = null
)

data class DailyReportListItemUi(
    val id: String,
    val outletId: String,
    val outletName: String,
    val dateMillis: Long,
    val dateLabel: String,
    val cashRevenue: Long,
    val qrisRevenue: Long,
    val totalRevenue: Long,
    val totalSold: Int,
    val totalExpense: Long,
    val damagedCount: Int,
    val hasAlert: Boolean,
    val hasAnomaly: Boolean = hasAlert,
    val anomalyReasonText: String? = null,
    val reviewStatus: ReportReviewStatus = ReportReviewStatus.PENDING,
    val reviewNote: String? = null,
    val reviewedByName: String? = null,
    val reviewedAtLabel: String? = null
)

data class ReportProductLineUi(
    val id: String,
    val productName: String,
    val quantity: Int,
    val price: Long,
    val subtotal: Long
)

data class ReportExpenseLineUi(
    val id: String,
    val categoryLabel: String,
    val amount: Long,
    val note: String?
)

data class ReportDamagedLineUi(
    val id: String,
    val materialName: String,
    val quantityText: String,
    val note: String?,
    val estimatedLoss: Long = 0L
)

data class SingleReportDetailUi(
    val id: String,
    val outletName: String,
    val dateLabel: String,
    val fullDateLabel: String,
    val timeLabel: String,
    val createdByName: String? = null,
    val cashRevenue: Long,
    val qrisRevenue: Long,
    val totalRevenue: Long,
    val totalSold: Int,
    val productLines: List<ReportProductLineUi>,
    val expenseLines: List<ReportExpenseLineUi>,
    val totalExpense: Long,
    val damagedLines: List<ReportDamagedLineUi>,
    val damagedEstimatedLoss: Long = 0L,
    val hasAnomaly: Boolean = false,
    val anomalyReasonText: String? = null,
    val reviewStatus: ReportReviewStatus = ReportReviewStatus.PENDING,
    val reviewNote: String? = null,
    val reviewedByName: String? = null,
    val reviewedAtLabel: String? = null
)

data class DamagedSummaryItemUi(
    val materialId: String,
    val name: String,
    val quantityText: String,
    val estimatedLoss: Long = 0L
)

data class RevenueTrendBarUi(
    val label: String,
    val detailLabel: String,
    val revenue: Long,
    val heightFraction: Float,
    val isHighlighted: Boolean
)

data class OutletPeriodBreakdownUi(
    val outletId: String,
    val outletName: String,
    val reportCount: Int,
    val totalRevenue: Long,
    val totalSold: Int,
    val totalExpense: Long,
    val damagedUnits: Int
)

data class ProductPeriodBreakdownUi(
    val productId: String,
    val productName: String,
    val totalQuantity: Int,
    val totalSubtotal: Long
)

data class ReportPeriodSummaryUi(
    val periodLabel: String,
    val dateRangeText: String,
    val reportCount: Int = 0,
    val contributingOutletsCount: Int = 0,
    val totalRevenue: Long = 0L,
    val cashRevenue: Long = 0L,
    val qrisRevenue: Long = 0L,
    val cashShareFraction: Float = 0f,
    val totalSold: Int = 0,
    val totalExpense: Long = 0L,
    val netRevenue: Long = 0L,
    val damagedTotalUnits: Int = 0,
    val damagedEstimatedLoss: Long = 0L,
    val deltaTrend: Int? = null,
    val deltaText: String = "Belum ada pembanding periode lalu",
    val maxBarRevenueText: String = "Rp0",
    val netRevenueText: String = "Rp0",
    val totalSalesValueText: String = "Rp0",
    val totalProductsSoldText: String = "0 pcs terjual",
    val totalProductsPcsText: String = "0 pcs",
    val operationalCostValueText: String = "Rp0",
    val operationalCostPercentText: String = "0% dari omzet",
    val estimatedProfitValueText: String = "Rp0",
    val cashSalesText: String = "Rp0",
    val qrisSalesText: String = "Rp0",
    val gasExpenseText: String = "Rp0",
    val plasticExpenseText: String = "Rp0",
    val otherExpenseText: String = "Rp0",
    val totalExpenseText: String = "Rp0",
    val damagedLossValueText: String = "Rp0",
    val trendBars: List<RevenueTrendBarUi> = emptyList(),
    val outletBreakdowns: List<OutletPeriodBreakdownUi> = emptyList(),
    val productBreakdowns: List<ProductPeriodBreakdownUi> = emptyList(),
    val damagedItems: List<DamagedSummaryItemUi> = emptyList()
)

data class CatalogItemUi(
    val id: String,
    val name: String,
    val categoryId: String = "",
    val category: String,
    val isProduct: Boolean,
    val priceOrCost: Long,
    val unit: UnitType = UnitType.PCS,
    val saleType: ProductSaleType = ProductSaleType.SATUAN,
    val pcsPerPack: Int = 1,
    val unitLabel: String,
    val subtitleText: String,
    val statusBadge: String,
    val isWarning: Boolean,
    val isActive: Boolean = true,
    val photoUrl: String? = null
)

data class OwnerNotificationUi(
    val id: String,
    val title: String,
    val description: String,
    val time: String,
    val isNeedsReview: Boolean,
    val targetOutletId: String? = null,
    val targetReportId: String? = null
)

data class AddOutletFormState(
    val editingOutletId: String? = null,
    val name: String = "",
    val address: String = "",
    val latitude: Double = DEFAULT_MEDAN_LAT,
    val longitude: Double = DEFAULT_MEDAN_LNG,
    val hasCustomCoordinate: Boolean = false,
    val openTime: String = "0800",
    val closeTime: String = "2100",
    val dailyTargetInput: String = "2000000",
    val isActive: Boolean = true,
    val selectedStaffIds: Set<String> = emptySet(),
    val existingPhotoUrl: String? = null,
    val pendingPhotoBytes: ByteArray? = null,
    val removeExistingPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class AddUserFormState(
    val selectedRole: Role = Role.OUTLET,
    val fullName: String = "",
    val loginCode: String = "",
    val isLoginCodeEdited: Boolean = false,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val selectedOutletId: String = "",
    val pendingPhotoBytes: ByteArray? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AddUserFormState) return false
        val bytesEqual = (pendingPhotoBytes == null && other.pendingPhotoBytes == null) ||
            (pendingPhotoBytes != null && other.pendingPhotoBytes != null && pendingPhotoBytes.contentEquals(other.pendingPhotoBytes))
        return selectedRole == other.selectedRole &&
            fullName == other.fullName &&
            loginCode == other.loginCode &&
            isLoginCodeEdited == other.isLoginCodeEdited &&
            email == other.email &&
            password == other.password &&
            confirmPassword == other.confirmPassword &&
            selectedOutletId == other.selectedOutletId &&
            bytesEqual &&
            isSaving == other.isSaving &&
            errorMessage == other.errorMessage
    }

    override fun hashCode(): Int {
        var result = selectedRole.hashCode()
        result = 31 * result + fullName.hashCode()
        result = 31 * result + loginCode.hashCode()
        result = 31 * result + isLoginCodeEdited.hashCode()
        result = 31 * result + email.hashCode()
        result = 31 * result + password.hashCode()
        result = 31 * result + confirmPassword.hashCode()
        result = 31 * result + selectedOutletId.hashCode()
        result = 31 * result + (pendingPhotoBytes?.contentHashCode() ?: 0)
        result = 31 * result + isSaving.hashCode()
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        return result
    }
}

data class AddCatalogItemFormState(
    val editingItemId: String? = null,
    val name: String = "",
    val isProduct: Boolean = false,
    val categoryInput: String = "",
    val priceOrCostInput: String = "",
    val unit: UnitType = UnitType.PCS,
    val saleType: ProductSaleType = ProductSaleType.SATUAN,
    val pcsPerPackInput: String = "",
    val isActive: Boolean = true,
    val existingPhotoUrl: String? = null,
    val pendingPhotoBytes: ByteArray? = null,
    val removeExistingPhoto: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class OwnerUiState(
    val ownerName: String = "Owner",
    val ownerEmail: String = "",
    val ownerInitials: String = "O",
    val ownerPhotoUrl: String? = null,
    val todayDateLabel: String = "",

    val outlets: List<Outlet> = emptyList(),
    val users: List<User> = emptyList(),
    val reports: List<DailyReport> = emptyList(),
    val reportProducts: List<DailyReportProduct> = emptyList(),
    val expenses: List<DailyReportExpense> = emptyList(),
    val damagedMaterials: List<DailyReportDamagedMaterial> = emptyList(),
    val materials: List<Material> = emptyList(),
    val products: List<Product> = emptyList(),
    val distributions: List<MaterialDistribution> = emptyList(),

    val outletItems: List<OutletPerformanceUi> = emptyList(),
    val staffItems: List<StaffItemUi> = emptyList(),
    val reportListItems: List<DailyReportListItemUi> = emptyList(),
    val dashboardMetrics: OwnerDashboardMetrics = OwnerDashboardMetrics(),

    val outletSearchQuery: String = "",
    val outletFilter: String = "Semua",
    val outletSortField: OutletSortField = OutletSortField.PROFIT,
    val outletSortDirection: SortDirection = SortDirection.DESC,
    val outletTabMode: OutletTabMode = OutletTabMode.PERFORMANCE,

    val staffSearchQuery: String = "",
    val staffRoleFilter: String = "Semua",

    val todayTotalRevenue: Long = 0L,
    val todayDeltaPercentText: String = "Belum ada pembanding kemarin",
    val activeOutletsCount: Int = 0,
    val openOutletsCount: Int = 0,
    val closedOutletsCount: Int = 0,
    val todayTotalSold: Int = 0,
    val todayTotalExpenses: Long = 0L,
    val todayExpenseTransactionsCount: Int = 0,
    val reviewReportsCount: Int = 0,

    val reportTabMode: ReportTabMode = ReportTabMode.SUMMARY,
    val selectedReportPeriod: String = "30 Hari",
    val reportCustomStartMillis: Long? = null,
    val reportCustomEndMillis: Long? = null,
    val reportSearchQuery: String = "",
    val reportOutletFilterId: String? = null,
    val reportDateFilter: String = "Semua",
    val reportSelectedDateMillis: Long? = null,
    val listCustomStartMillis: Long? = null,
    val listCustomEndMillis: Long? = null,
    val reportReviewFilter: ReportReviewFilter = ReportReviewFilter.ALL,
    val isReviewActionLoading: Boolean = false,

    val catalogItems: List<CatalogItemUi> = emptyList(),

    val notifications: List<OwnerNotificationUi> = defaultNotifications(),
    val readNotificationIds: Set<String> = emptySet(),

    val addOutletForm: AddOutletFormState = AddOutletFormState(),
    val addUserForm: AddUserFormState = AddUserFormState(),

    val hasFirestoreSync: Boolean = false,
    val isLoading: Boolean = false,
    val isUpdatingOutletPhoto: Boolean = false,
    val backendError: String? = null
)

sealed interface OwnerUiEvent {
    data class OutletSearchChanged(val query: String) : OwnerUiEvent
    data class OutletFilterSelected(val filter: String) : OwnerUiEvent
    data class OutletSortChanged(val field: OutletSortField, val direction: SortDirection) : OwnerUiEvent
    data class OutletTabSelected(val mode: OutletTabMode) : OwnerUiEvent
    data class ToggleOutletOpenStatus(val outletId: String) : OwnerUiEvent
    data class SaveOutletRoutinePreset(val outletId: String, val items: List<RoutinePresetItem>) : OwnerUiEvent
    data class UpdateOutletPhoto(val outletId: String, val jpegBytes: ByteArray) : OwnerUiEvent
    data class RemoveOutletPhoto(val outletId: String) : OwnerUiEvent

    data class StaffSearchChanged(val query: String) : OwnerUiEvent
    data class StaffRoleFilterSelected(val filter: String) : OwnerUiEvent
    data class AssignStaffToOutlet(val outletId: String, val staffIds: Set<String>) : OwnerUiEvent
    data class ReassignSingleStaffOutlet(val userId: String, val outletId: String?) : OwnerUiEvent
    data class ToggleUserActive(val userId: String) : OwnerUiEvent

    data class ReportTabSelected(val mode: ReportTabMode) : OwnerUiEvent
    data class ReportPeriodSelected(val period: String) : OwnerUiEvent
    data class ReportCustomRangeSelected(val startMillis: Long?, val endMillis: Long?) : OwnerUiEvent
    data class ReportSearchChanged(val query: String) : OwnerUiEvent
    data class ReportOutletFilterSelected(val outletId: String?) : OwnerUiEvent
    data class ReportDateFilterSelected(val filter: String) : OwnerUiEvent
    data class ReportSpecificDateSelected(val dateMillis: Long?) : OwnerUiEvent
    data class ReportListCustomRangeSelected(val startMillis: Long?, val endMillis: Long?) : OwnerUiEvent
    data class ReportReviewFilterSelected(val filter: ReportReviewFilter) : OwnerUiEvent
    data class ApproveDailyReport(val reportId: String, val note: String? = null) : OwnerUiEvent
    data class RejectDailyReport(val reportId: String, val reason: String) : OwnerUiEvent

    data class StartEditOutlet(val outletId: String) : OwnerUiEvent
    data class AddOutletNameChanged(val name: String) : OwnerUiEvent
    data class AddOutletAddressChanged(val address: String) : OwnerUiEvent
    data class AddOutletCoordinateChanged(val latitude: Double, val longitude: Double) : OwnerUiEvent
    data class AddOutletOpenTimeChanged(val openTime: String) : OwnerUiEvent
    data class AddOutletCloseTimeChanged(val closeTime: String) : OwnerUiEvent
    data class AddOutletTargetChanged(val targetInput: String) : OwnerUiEvent
    data class AddOutletActiveChanged(val isActive: Boolean) : OwnerUiEvent
    data class ToggleAddOutletStaff(val userId: String) : OwnerUiEvent
    data class AddOutletPhotoSelected(val jpegBytes: ByteArray) : OwnerUiEvent
    data object AddOutletPhotoRemoved : OwnerUiEvent
    data class AddOutletPhotoError(val message: String) : OwnerUiEvent
    data object ResetAddOutletForm : OwnerUiEvent
    data object SubmitNewOutlet : OwnerUiEvent

    data class InitAddUserForm(val preselectedOutletId: String?) : OwnerUiEvent
    data class AddUserRoleSelected(val role: Role) : OwnerUiEvent
    data class AddUserNameChanged(val fullName: String) : OwnerUiEvent
    data class AddUserLoginCodeChanged(val loginCode: String) : OwnerUiEvent
    data class AddUserEmailChanged(val email: String) : OwnerUiEvent
    data class AddUserPasswordChanged(val password: String) : OwnerUiEvent
    data class AddUserConfirmPasswordChanged(val confirmPassword: String) : OwnerUiEvent
    data class AddUserOutletSelected(val outletId: String) : OwnerUiEvent
    data class AddUserPhotoSelected(val jpegBytes: ByteArray) : OwnerUiEvent
    data object AddUserPhotoRemoved : OwnerUiEvent
    data class AddUserPhotoError(val message: String) : OwnerUiEvent
    data object SubmitNewUser : OwnerUiEvent

    data object MarkAllNotificationsRead : OwnerUiEvent
    data object DismissBackendError : OwnerUiEvent
}

sealed interface OwnerUiEffect {
    data class ShowSnackbar(val message: String) : OwnerUiEffect
    data object NavigateBack : OwnerUiEffect
}
