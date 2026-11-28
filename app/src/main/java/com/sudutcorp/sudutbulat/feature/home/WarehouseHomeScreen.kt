package com.sudutcorp.sudutbulat.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.feature.distribution.AdditionalDistributionSubTab
import com.sudutcorp.sudutbulat.feature.distribution.ApproveDistributionMethodDialog
import com.sudutcorp.sudutbulat.feature.distribution.DistributionDetailBottomSheet
import com.sudutcorp.sudutbulat.feature.distribution.DistributionStatusFilter
import com.sudutcorp.sudutbulat.feature.distribution.OutletPresetListBottomSheet
import com.sudutcorp.sudutbulat.feature.distribution.RejectDistributionDialog
import com.sudutcorp.sudutbulat.feature.distribution.RoutinePresetEditorBottomSheet
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseDistributionTab
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEffect
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEvent
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiState
import com.sudutcorp.sudutbulat.navigation.OwnerSubRoutes
import com.sudutcorp.sudutbulat.navigation.navigateSingle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal const val MAX_DASHBOARD_REQUESTS = 3
internal const val MAX_DASHBOARD_PENDING_OUTLETS = 4
internal const val MAX_DASHBOARD_RECENT_ACTIVITY = 3


@Composable
fun WarehouseHomeScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: WarehouseUiState = WarehouseUiState(),
    effects: Flow<WarehouseUiEffect> = emptyFlow(),
    onEvent: (WarehouseUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    onOpenCatalogTab: () -> Unit = {},
    onOpenDistributionTab: () -> Unit = {}
) {
    var showOutletPresetListSheet by rememberSaveable { mutableStateOf(false) }
    var editingPresetOutletId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailDistributionId by rememberSaveable { mutableStateOf<String?>(null) }
    var approvingDistributionId by rememberSaveable { mutableStateOf<String?>(null) }
    var rejectingDistributionId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            if (effect is WarehouseUiEffect.RoutinePresetSaved) {
                editingPresetOutletId = null
            }
        }
    }

    val firstName = remember(uiState.adminName) {
        uiState.adminName.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: "Gudang"
    }
    val activeMaterialIds = remember(uiState.activeMaterials) {
        uiState.activeMaterials.map { it.id }.toSet()
    }
    val openDistributionWithFilter: (WarehouseDistributionTab, DistributionStatusFilter) -> Unit = remember(
        onEvent,
        onOpenDistributionTab
    ) {
        { tab, statusFilter ->
            onEvent(WarehouseUiEvent.SelectDistributionTab(tab))
            onEvent(WarehouseUiEvent.SelectStatusFilter(tab, statusFilter))
            onOpenDistributionTab()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SBPageHeader(
                eyebrow = "Dashboard Gudang",
                title = "Halo, $firstName",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick
            )
            if (uiState.todayDateLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SBColor.Grey_100
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.calendar),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = SBColor.Grey_500
                        )
                        Text(
                            text = uiState.todayDateLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_500
                        )
                    }
                }
            }
        }

        WarehouseHeroProgressCard(
            completedCount = uiState.outletsCompletedMorningCount,
            totalActiveOutlets = uiState.activeOutlets.size,
            pendingOutletsCount = uiState.outletsPendingMorning.size,
            metrics = uiState.dashboardMetrics
        )

        WarehouseKpiGrid(
            metrics = uiState.dashboardMetrics,
            pendingRequestsCount = uiState.pendingRequests.size,
            activeMaterialsCount = uiState.activeMaterials.size,
            totalActiveOutlets = uiState.activeOutlets.size,
            onInTransitClick = {
                openDistributionWithFilter(WarehouseDistributionTab.ROUTINE, DistributionStatusFilter.SENT)
            },
            onPendingRequestsClick = {
                onEvent(WarehouseUiEvent.SelectAdditionalSubTab(AdditionalDistributionSubTab.UNCONFIRMED))
                openDistributionWithFilter(WarehouseDistributionTab.ADDITIONAL, DistributionStatusFilter.ALL)
            },
            onConfirmedClick = {
                openDistributionWithFilter(WarehouseDistributionTab.ROUTINE, DistributionStatusFilter.RECEIVED)
            },
            onCatalogClick = onOpenCatalogTab
        )

        if (uiState.todayIssueCards.isNotEmpty()) {
            val firstIssue = uiState.todayIssueCards.first()
            WarehouseIssueBanner(
                issueCount = uiState.todayIssueCards.size,
                onClick = {
                    if (uiState.todayIssueCards.size == 1) {
                        detailDistributionId = firstIssue.id
                    } else {
                        val targetTab = if (firstIssue.type == DistributionType.ADDITIONAL) {
                            WarehouseDistributionTab.ADDITIONAL
                        } else {
                            WarehouseDistributionTab.ROUTINE
                        }
                        openDistributionWithFilter(targetTab, DistributionStatusFilter.ALL)
                    }
                }
            )
        }

        WarehouseQuickActionsRow(
            onCreateDistribution = {
                navController.navigateSingle(
                    route = OwnerSubRoutes.CreateDistribution,
                    beforeNavigate = { onEvent(WarehouseUiEvent.InitCreateForm(null)) }
                )
            },
            onManagePresets = { showOutletPresetListSheet = true },
            onOpenCatalog = onOpenCatalogTab
        )

        WarehousePendingRequestsSection(
            pendingRequests = uiState.pendingRequests,
            isActionLoading = uiState.isActionLoading,
            onSeeAllClick = {
                onEvent(WarehouseUiEvent.SelectAdditionalSubTab(AdditionalDistributionSubTab.UNCONFIRMED))
                openDistributionWithFilter(WarehouseDistributionTab.ADDITIONAL, DistributionStatusFilter.ALL)
            },
            onCardClick = { detailDistributionId = it },
            onApprove = { approvingDistributionId = it },
            onRejectClick = { rejectingDistributionId = it }
        )

        if (uiState.outletsPendingMorning.isNotEmpty()) {
            WarehousePendingOutletsSection(
                outlets = uiState.outletsPendingMorning,
                activeMaterialIds = activeMaterialIds,
                onSeeAllClick = {
                    openDistributionWithFilter(WarehouseDistributionTab.ROUTINE, DistributionStatusFilter.NOT_SENT)
                },
                onSendOutletClick = { outletId ->
                    navController.navigateSingle(
                        route = OwnerSubRoutes.CreateDistribution,
                        beforeNavigate = { onEvent(WarehouseUiEvent.InitCreateForm(outletId)) }
                    )
                }
            )
        }

        WarehouseRecentActivitySection(
            recentCards = uiState.todayRecentCards,
            onHistoryClick = {
                openDistributionWithFilter(WarehouseDistributionTab.HISTORY, DistributionStatusFilter.ALL)
            },
            onCardClick = { detailDistributionId = it }
        )
    }

    if (showOutletPresetListSheet) {
        OutletPresetListBottomSheet(
            outlets = uiState.activeOutlets,
            onDismiss = { showOutletPresetListSheet = false },
            onSelectOutlet = { outletId ->
                showOutletPresetListSheet = false
                editingPresetOutletId = outletId
            }
        )
    }

    val editingPresetOutlet = editingPresetOutletId?.let { id ->
        uiState.activeOutlets.firstOrNull { it.id == id } ?: uiState.outlets.firstOrNull { it.id == id }
    }
    if (editingPresetOutlet != null) {
        val displayName = if (editingPresetOutlet.name.startsWith("Outlet", ignoreCase = true)) {
            editingPresetOutlet.name
        } else {
            "Outlet ${editingPresetOutlet.name}"
        }
        RoutinePresetEditorBottomSheet(
            outletName = displayName,
            activeMaterials = uiState.activeMaterials,
            initialPreset = editingPresetOutlet.routinePreset,
            isSaving = uiState.isActionLoading,
            onDismiss = { editingPresetOutletId = null },
            onSave = { items ->
                onEvent(WarehouseUiEvent.SaveOutletRoutinePreset(editingPresetOutlet.id, items))
            }
        )
    }

    val detailCard = detailDistributionId?.let { id -> uiState.distributionCards.firstOrNull { it.id == id } }
    if (detailCard != null) {
        DistributionDetailBottomSheet(
            card = detailCard,
            isActionLoading = uiState.isActionLoading,
            onDismiss = { detailDistributionId = null },
            onApprove = {
                detailDistributionId = null
                approvingDistributionId = detailCard.id
            },
            onMarkArrived = {
                onEvent(WarehouseUiEvent.MarkDistributionArrived(detailCard.id))
                detailDistributionId = null
            },
            onReject = {
                detailDistributionId = null
                rejectingDistributionId = detailCard.id
            }
        )
    }

    val approvingCard = approvingDistributionId?.let { id -> uiState.distributionCards.firstOrNull { it.id == id } }
    if (approvingCard != null) {
        ApproveDistributionMethodDialog(
            outletName = approvingCard.outletName,
            initialMethod = approvingCard.deliveryMethod,
            onDismiss = { approvingDistributionId = null },
            onConfirm = { method ->
                onEvent(WarehouseUiEvent.ApproveRequest(approvingCard.id, method))
                approvingDistributionId = null
            }
        )
    }

    val rejectingCard = rejectingDistributionId?.let { id -> uiState.distributionCards.firstOrNull { it.id == id } }
    if (rejectingCard != null) {
        RejectDistributionDialog(
            outletName = rejectingCard.outletName,
            onDismiss = { rejectingDistributionId = null },
            onConfirm = { reason ->
                onEvent(WarehouseUiEvent.RejectRequest(rejectingCard.id, reason))
                rejectingDistributionId = null
            }
        )
    }
}
