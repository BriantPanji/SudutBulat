package com.sudutcorp.sudutbulat.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.distribution.AdditionalDistributionSubTab
import com.sudutcorp.sudutbulat.feature.distribution.DistributionScreen
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseDistributionTab
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEffect
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEvent
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiState
import com.sudutcorp.sudutbulat.feature.home.HomeScreen
import com.sudutcorp.sudutbulat.feature.home.OutletHomeScreen
import com.sudutcorp.sudutbulat.feature.home.WarehouseHomeScreen
import com.sudutcorp.sudutbulat.feature.outlet.OutletScreen
import com.sudutcorp.sudutbulat.feature.outlet.OutletStockFilter
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEffect
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.owner.OutletTabMode
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState
import com.sudutcorp.sudutbulat.feature.owner.ReportPeriodSummaryUi
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter
import com.sudutcorp.sudutbulat.feature.owner.ReportTabMode
import com.sudutcorp.sudutbulat.feature.profile.ProfileScreen
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiEvent
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiState
import com.sudutcorp.sudutbulat.feature.report.OutletReportScreen
import com.sudutcorp.sudutbulat.feature.report.OwnerReportScreen
import com.sudutcorp.sudutbulat.feature.report.defaultReportPeriodSummary
import com.sudutcorp.sudutbulat.feature.stock.CatalogUiEffect
import com.sudutcorp.sudutbulat.feature.stock.CatalogUiEvent
import com.sudutcorp.sudutbulat.feature.stock.CatalogUiState
import com.sudutcorp.sudutbulat.feature.stock.GudangStockScreen
import com.sudutcorp.sudutbulat.feature.stock.OutletStockScreen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@Composable
fun RoleTabContent(
    role: Role,
    pageIndex: Int,
    navController: NavHostController,
    onLogout: () -> Unit,
    userEmail: String? = null,
    ownerUiState: OwnerUiState = OwnerUiState(),
    reportSummary: ReportPeriodSummaryUi = defaultReportPeriodSummary(),
    onOwnerEvent: (OwnerUiEvent) -> Unit = {},
    warehouseUiState: WarehouseUiState = WarehouseUiState(),
    warehouseEffects: Flow<WarehouseUiEffect> = emptyFlow(),
    onWarehouseEvent: (WarehouseUiEvent) -> Unit = {},
    catalogUiState: CatalogUiState = CatalogUiState(),
    catalogEffects: Flow<CatalogUiEffect> = emptyFlow(),
    onCatalogEvent: (CatalogUiEvent) -> Unit = {},
    outletUiState: OutletUiState = OutletUiState(),
    outletEffects: Flow<OutletUiEffect> = emptyFlow(),
    onOutletEvent: (OutletUiEvent) -> Unit = {},
    profileUiState: ProfileUiState = ProfileUiState(),
    onProfileEvent: (ProfileUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onSelectTab: (Int) -> Unit = {}
) {
    when (role) {
        Role.OWNER -> when (pageIndex) {
            0 -> HomeScreen(
                navController = navController,
                uiState = ownerUiState,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications,
                onSeeAllOutletsClick = {
                    onOwnerEvent(OwnerUiEvent.OutletTabSelected(OutletTabMode.PERFORMANCE))
                    onSelectTab(1)
                },
                onOutletClick = { outletId ->
                    navController.navigateSingle(OwnerSubRoutes.DetailOutlet(outletId))
                },
                onReviewReportsClick = {
                    onOwnerEvent(OwnerUiEvent.ReportTabSelected(ReportTabMode.LIST))
                    onOwnerEvent(OwnerUiEvent.ReportReviewFilterSelected(ReportReviewFilter.NEEDS_REVIEW))
                    onSelectTab(2)
                },
                onOpenReportsSummaryClick = {
                    onOwnerEvent(OwnerUiEvent.ReportTabSelected(ReportTabMode.SUMMARY))
                    onSelectTab(2)
                },
                onOpenReportsListClick = {
                    onOwnerEvent(OwnerUiEvent.ReportTabSelected(ReportTabMode.LIST))
                    onOwnerEvent(OwnerUiEvent.ReportReviewFilterSelected(ReportReviewFilter.ALL))
                    onSelectTab(2)
                },
                onReportClick = { reportId ->
                    navController.navigateSingle(
                        OwnerSubRoutes.DetailReport(
                            period = ownerUiState.selectedReportPeriod,
                            reportId = reportId
                        )
                    )
                },
                onAddOutletClick = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.AddOutlet,
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.ResetAddOutletForm) }
                    )
                },
                onAddUserClick = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.AddUser(null),
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.InitAddUserForm(null)) }
                    )
                },
                onOpenCatalogClick = {
                    navController.navigateSingle(OwnerSubRoutes.Catalog)
                }
            )
            1 -> OutletScreen(
                navController = navController,
                uiState = ownerUiState,
                onEvent = onOwnerEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications,
                onOutletClick = { outletId ->
                    navController.navigateSingle(OwnerSubRoutes.DetailOutlet(outletId))
                },
                onAddOutletClick = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.AddOutlet,
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.ResetAddOutletForm) }
                    )
                },
                onStaffClick = { userId ->
                    navController.navigateSingle(OwnerSubRoutes.DetailStaff(userId))
                },
                onAddStaffAccountClick = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.AddUser(null),
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.InitAddUserForm(null)) }
                    )
                }
            )
            2 -> OwnerReportScreen(
                navController = navController,
                uiState = ownerUiState,
                reportSummary = reportSummary,
                onEvent = onOwnerEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications,
                onSeeDetailClick = { period ->
                    navController.navigateSingle(OwnerSubRoutes.DetailReport(period = period, reportId = null))
                },
                onReportItemClick = { reportId ->
                    navController.navigateSingle(OwnerSubRoutes.DetailReport(period = ownerUiState.selectedReportPeriod, reportId = reportId))
                }
            )
            3 -> ProfileScreen(
                navController = navController,
                onLogout = onLogout,
                userRole = role,
                userEmail = userEmail,
                ownerUiState = ownerUiState,
                profileUiState = profileUiState,
                onProfileEvent = onProfileEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNavigateToNotifications = onOpenNotifications,
                onNavigateToAddUser = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.AddUser(null),
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.InitAddUserForm(null)) }
                    )
                },
                onNavigateToOutletList = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.OutletList,
                        beforeNavigate = { onOwnerEvent(OwnerUiEvent.OutletTabSelected(OutletTabMode.OUTLET_LIST)) }
                    )
                },
                onNavigateToCatalog = {
                    navController.navigateSingle(OwnerSubRoutes.Catalog)
                },
                onNavigateToOwnerReviewReports = {
                    onOwnerEvent(OwnerUiEvent.ReportTabSelected(ReportTabMode.LIST))
                    onOwnerEvent(OwnerUiEvent.ReportReviewFilterSelected(ReportReviewFilter.NEEDS_REVIEW))
                    onSelectTab(2)
                }
            )
        }
        Role.WAREHOUSE -> when (pageIndex) {
            0 -> WarehouseHomeScreen(
                navController = navController,
                uiState = warehouseUiState,
                effects = warehouseEffects,
                onEvent = onWarehouseEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications,
                onOpenCatalogTab = { onSelectTab(1) },
                onOpenDistributionTab = { onSelectTab(2) }
            )
            1 -> GudangStockScreen(
                navController = navController,
                uiState = catalogUiState,
                effects = catalogEffects,
                onEvent = onCatalogEvent,
                roleEyebrow = "Admin Gudang",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications
            )
            2 -> DistributionScreen(
                navController = navController,
                uiState = warehouseUiState,
                effects = warehouseEffects,
                onEvent = onWarehouseEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications
            )
            3 -> ProfileScreen(
                navController = navController,
                onLogout = onLogout,
                userRole = role,
                userEmail = userEmail,
                warehouseUiState = warehouseUiState,
                catalogItemsCount = catalogUiState.catalogItems.size,
                profileUiState = profileUiState,
                onProfileEvent = onProfileEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNavigateToNotifications = onOpenNotifications,
                onNavigateToCreateDistribution = {
                    navController.navigateSingle(
                        route = OwnerSubRoutes.CreateDistribution,
                        beforeNavigate = { onWarehouseEvent(WarehouseUiEvent.InitCreateForm()) }
                    )
                },
                onNavigateToWarehouseRequests = {
                    onWarehouseEvent(WarehouseUiEvent.SelectDistributionTab(WarehouseDistributionTab.ADDITIONAL))
                    onWarehouseEvent(WarehouseUiEvent.SelectAdditionalSubTab(AdditionalDistributionSubTab.UNCONFIRMED))
                    onSelectTab(2)
                },
                onNavigateToWarehouseCatalog = {
                    onSelectTab(1)
                }
            )
        }
        Role.OUTLET -> when (pageIndex) {
            0 -> OutletHomeScreen(
                navController = navController,
                uiState = outletUiState,
                onEvent = onOutletEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications,
                onOpenStockTab = { onSelectTab(1) },
                onOpenReportTab = { onSelectTab(2) }
            )
            1 -> OutletStockScreen(
                navController = navController,
                uiState = outletUiState,
                effects = outletEffects,
                onEvent = onOutletEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications
            )
            2 -> OutletReportScreen(
                navController = navController,
                uiState = outletUiState,
                effects = outletEffects,
                onEvent = onOutletEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onOpenNotifications
            )
            3 -> ProfileScreen(
                navController = navController,
                onLogout = onLogout,
                userRole = role,
                userEmail = userEmail,
                outletUiState = outletUiState,
                onOutletEvent = onOutletEvent,
                profileUiState = profileUiState,
                onProfileEvent = onProfileEvent,
                unreadNotificationCount = unreadNotificationCount,
                onNavigateToNotifications = onOpenNotifications,
                onNavigateToOutletStockConfirm = {
                    onOutletEvent(OutletUiEvent.SelectStockFilter(OutletStockFilter.NEED_CONFIRM))
                    onSelectTab(1)
                },
                onNavigateToOutletStockRequest = {
                    onOutletEvent(OutletUiEvent.SetStockRequestSheetVisible(true))
                    onSelectTab(1)
                },
                onNavigateToOutletReport = {
                    onSelectTab(2)
                }
            )
        }
    }
}
