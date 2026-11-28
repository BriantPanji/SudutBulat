package com.sudutcorp.sudutbulat.feature.distribution

import com.sudutcorp.sudutbulat.core.util.SortDirection
import com.sudutcorp.sudutbulat.data.model.DeliveryMethod
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.RoutinePresetItem
import com.sudutcorp.sudutbulat.data.model.User

data class DistributionItemDetailUi(
    val id: String,
    val materialId: String,
    val materialName: String,
    val unitLabel: String,
    val quantitySent: Int,
    val quantityReceived: Int?,
    val note: String?
)

data class DistributionCardUi(
    val id: String,
    val outletId: String,
    val outletName: String,
    val createdByName: String,
    val confirmedByName: String?,
    val status: DistributionStatus,
    val type: DistributionType,
    val deliveryMethod: DeliveryMethod = DeliveryMethod.WAREHOUSE_COURIER,
    val totalQuantity: Int,
    val itemsSummary: String,
    val items: List<DistributionItemDetailUi>,
    val timeLabel: String,
    val todayTimeLabel: String,
    val sentTimeLabel: String?,
    val arrivedTimeLabel: String? = null,
    val confirmedTimeLabel: String?,
    val createdAtMillis: Long,
    val note: String?,
    val confirmationNote: String?,
    val receiptPhotoUrl: String? = null,
    val isToday: Boolean
)

data class CreateDistributionFormState(
    val selectedOutletId: String = "",
    val distributionType: DistributionType = DistributionType.ROUTINE,
    val deliveryMethod: DeliveryMethod = DeliveryMethod.WAREHOUSE_COURIER,
    val itemQuantities: Map<String, String> = emptyMap(),
    val note: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

data class WarehouseUiState(
    val adminName: String = "Admin Gudang",
    val adminInitials: String = "GD",
    val todayDateLabel: String = "",
    val outlets: List<Outlet> = emptyList(),
    val materials: List<Material> = emptyList(),
    val users: List<User> = emptyList(),
    val distributions: List<MaterialDistribution> = emptyList(),
    val activeOutlets: List<Outlet> = emptyList(),
    val activeMaterials: List<Material> = emptyList(),
    val outletsPendingMorning: List<Outlet> = emptyList(),
    val outletsCompletedMorningCount: Int = 0,
    val pendingRequests: List<DistributionCardUi> = emptyList(),
    val todayPendingAdditionalCount: Int = 0,
    val todayIssueCards: List<DistributionCardUi> = emptyList(),
    val todayRecentCards: List<DistributionCardUi> = emptyList(),
    val dashboardMetrics: WarehouseDashboardMetrics = WarehouseDashboardMetrics(),
    val distributionCards: List<DistributionCardUi> = emptyList(),
    val selectedTab: WarehouseDistributionTab = WarehouseDistributionTab.ROUTINE,
    val routineFilter: DistributionTabFilterState = DistributionTabFilterState(),
    val additionalFilter: DistributionTabFilterState = DistributionTabFilterState(),
    val historyFilter: DistributionTabFilterState = DistributionTabFilterState(),
    val createForm: CreateDistributionFormState = CreateDistributionFormState(),
    val isActionLoading: Boolean = false,
    val backendError: String? = null
) {
    fun filterFor(tab: WarehouseDistributionTab): DistributionTabFilterState = when (tab) {
        WarehouseDistributionTab.ROUTINE -> routineFilter
        WarehouseDistributionTab.ADDITIONAL -> additionalFilter
        WarehouseDistributionTab.HISTORY -> historyFilter
    }
}

sealed interface WarehouseUiEvent {
    data class SelectDistributionTab(val tab: WarehouseDistributionTab) : WarehouseUiEvent
    data class SelectAdditionalSubTab(val subTab: AdditionalDistributionSubTab) : WarehouseUiEvent
    data class UpdateSearchQuery(val tab: WarehouseDistributionTab, val query: String) : WarehouseUiEvent
    data class SelectStatusFilter(val tab: WarehouseDistributionTab, val statusFilter: DistributionStatusFilter) : WarehouseUiEvent
    data class SelectOutletFilter(val tab: WarehouseDistributionTab, val outletId: String?) : WarehouseUiEvent
    data class UpdateSort(
        val tab: WarehouseDistributionTab,
        val field: DistributionSortField,
        val direction: SortDirection
    ) : WarehouseUiEvent
    data class SelectHistoryDate(val dateMillis: Long?) : WarehouseUiEvent
    data class ResetTabFilters(val tab: WarehouseDistributionTab) : WarehouseUiEvent

    data class InitCreateForm(
        val preselectedOutletId: String? = null,
        val defaultType: DistributionType = DistributionType.ROUTINE
    ) : WarehouseUiEvent
    data class SelectOutlet(val outletId: String) : WarehouseUiEvent
    data object ApplyOutletPresetToForm : WarehouseUiEvent
    data class SaveOutletRoutinePreset(
        val outletId: String,
        val items: List<RoutinePresetItem>
    ) : WarehouseUiEvent
    data class UpdateItemQuantity(val materialId: String, val qtyInput: String) : WarehouseUiEvent
    data class SelectDeliveryMethod(val method: DeliveryMethod) : WarehouseUiEvent
    data class UpdateNote(val note: String) : WarehouseUiEvent
    data object SubmitCreateDistribution : WarehouseUiEvent
    data class ApproveRequest(
        val distributionId: String,
        val deliveryMethod: DeliveryMethod = DeliveryMethod.WAREHOUSE_COURIER
    ) : WarehouseUiEvent
    data class MarkDistributionArrived(val distributionId: String) : WarehouseUiEvent
    data class RejectRequest(val distributionId: String, val reason: String) : WarehouseUiEvent
}

sealed interface WarehouseUiEffect {
    data class ShowSnackbar(val message: String) : WarehouseUiEffect
    data object DistributionSaved : WarehouseUiEffect
    data object RoutinePresetSaved : WarehouseUiEffect
}
