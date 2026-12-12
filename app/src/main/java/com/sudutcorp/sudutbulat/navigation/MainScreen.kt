package com.sudutcorp.sudutbulat.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.sudutcorp.sudutbulat.SudutBulatApplication
import com.sudutcorp.sudutbulat.core.components.AIFab
import com.sudutcorp.sudutbulat.core.components.SBNotificationToastHost
import com.sudutcorp.sudutbulat.core.components.SBSnackbar
import com.sudutcorp.sudutbulat.core.export.CsvExportDataset
import com.sudutcorp.sudutbulat.core.notification.PushNotificationPayload
import com.sudutcorp.sudutbulat.data.DefaultAppContainer
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.aichat.AiChatScreen
import com.sudutcorp.sudutbulat.feature.aichat.AiChatUiEffect
import com.sudutcorp.sudutbulat.feature.aichat.AiChatUiEvent
import com.sudutcorp.sudutbulat.feature.aichat.AiChatUiState
import com.sudutcorp.sudutbulat.feature.aichat.AiChatViewModel
import com.sudutcorp.sudutbulat.feature.distribution.AdditionalDistributionSubTab
import com.sudutcorp.sudutbulat.feature.distribution.CreateDistributionScreen
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseDistributionTab
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEffect
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiEvent
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseUiState
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseViewModel
import com.sudutcorp.sudutbulat.feature.notification.NotificationItemUi
import com.sudutcorp.sudutbulat.feature.notification.NotificationUiEvent
import com.sudutcorp.sudutbulat.feature.notification.NotificationViewModel
import com.sudutcorp.sudutbulat.feature.notification.OwnerNotificationScreen
import com.sudutcorp.sudutbulat.feature.outlet.AddOutletScreen
import com.sudutcorp.sudutbulat.feature.outlet.OutletArrivedReminderHost
import com.sudutcorp.sudutbulat.feature.outlet.OutletScreen
import com.sudutcorp.sudutbulat.feature.outlet.OutletStockFilter
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEffect
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.outlet.OutletViewModel
import com.sudutcorp.sudutbulat.feature.outlet.OwnerDetailOutletScreen
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEffect
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState
import com.sudutcorp.sudutbulat.feature.owner.OwnerViewModel
import com.sudutcorp.sudutbulat.feature.owner.buildSingleReportDetail
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiEffect
import com.sudutcorp.sudutbulat.feature.profile.ProfileUiEvent
import com.sudutcorp.sudutbulat.feature.profile.ProfileViewModel
import com.sudutcorp.sudutbulat.feature.report.OwnerDetailReportScreen
import com.sudutcorp.sudutbulat.feature.report.defaultReportPeriodSummary
import com.sudutcorp.sudutbulat.feature.stock.CatalogUiEffect
import com.sudutcorp.sudutbulat.feature.stock.CatalogUiState
import com.sudutcorp.sudutbulat.feature.stock.CatalogViewModel
import com.sudutcorp.sudutbulat.feature.stock.GudangStockScreen
import com.sudutcorp.sudutbulat.feature.user.AddUserScreen
import com.sudutcorp.sudutbulat.feature.user.OwnerDetailStaffScreen
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    userRole: Role = Role.OWNER,
    userEmail: String? = null,
    pendingPushPayload: PushNotificationPayload? = null,
    onConsumePushPayload: () -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    val appContainer = remember(context) {
        (context.applicationContext as? SudutBulatApplication)?.container
            ?: DefaultAppContainer(context.applicationContext)
    }
    // Role-scoped ViewModels bound to AppRoutes.Main NavBackStackEntry lifecycle (survive rotation, clear on logout)
    val needsOwnerVm = userRole == Role.OWNER
    val needsWarehouseVm = userRole == Role.WAREHOUSE
    val needsCatalogVm = userRole == Role.WAREHOUSE
    val needsOutletVm = userRole == Role.OUTLET

    val ownerViewModel: OwnerViewModel? =
        if (needsOwnerVm) viewModel(factory = appContainer.viewModelFactory) else null
    val aiChatViewModel: AiChatViewModel? =
        if (needsOwnerVm) viewModel(factory = appContainer.viewModelFactory) else null
    val warehouseViewModel: WarehouseViewModel? =
        if (needsWarehouseVm) viewModel(factory = appContainer.viewModelFactory) else null
    val catalogViewModel: CatalogViewModel? =
        if (needsCatalogVm) viewModel(factory = appContainer.viewModelFactory) else null
    val outletViewModel: OutletViewModel? =
        if (needsOutletVm) viewModel(factory = appContainer.viewModelFactory) else null
    val profileViewModel: ProfileViewModel = viewModel(factory = appContainer.viewModelFactory)
    val notificationViewModel: NotificationViewModel = viewModel(factory = appContainer.viewModelFactory)

    val ownerUiState = ownerViewModel?.state?.collectAsStateWithLifecycle()?.value ?: OwnerUiState()
    val warehouseUiState = warehouseViewModel?.state?.collectAsStateWithLifecycle()?.value ?: WarehouseUiState()
    val catalogUiState = catalogViewModel?.state?.collectAsStateWithLifecycle()?.value ?: CatalogUiState()
    val outletUiState = outletViewModel?.state?.collectAsStateWithLifecycle()?.value ?: OutletUiState()
    val profileUiState by profileViewModel.state.collectAsStateWithLifecycle()
    val notificationUiState by notificationViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(userRole, userEmail) {
        notificationViewModel.onEvent(
            NotificationUiEvent.SetActiveContext(
                role = userRole,
                userEmail = userEmail
            )
        )
        if (userRole == Role.OWNER) {
            aiChatViewModel?.onEvent(
                AiChatUiEvent.SetOwnerContext(userEmail ?: "owner")
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var snackbarJob by remember { mutableStateOf<Job?>(null) }

    val showQuickSnackbar: (String) -> Unit = { message ->
        snackbarJob?.cancel()
        snackbarHostState.currentSnackbarData?.dismiss()
        val isError = message.startsWith("Gagal", ignoreCase = true) ||
            message.contains("error", ignoreCase = true) ||
            message.contains("PERMISSION_DENIED", ignoreCase = true)
        val autoDismissMs = if (isError) 3_800L else 2_200L
        snackbarJob = coroutineScope.launch {
            launch {
                delay(autoDismissMs)
                snackbarHostState.currentSnackbarData?.dismiss()
            }
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Indefinite
            )
        }
    }

    LaunchedEffect(ownerViewModel, aiChatViewModel, warehouseViewModel, catalogViewModel, outletViewModel, profileViewModel) {
        ownerViewModel?.let { vm ->
            launch {
                vm.effects.collect { effect ->
                    if (effect is OwnerUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
        }
        aiChatViewModel?.let { vm ->
            launch {
                vm.effects.collect { effect ->
                    if (effect is AiChatUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
        }
        warehouseViewModel?.let { vm ->
            launch {
                vm.effects.collect { effect ->
                    if (effect is WarehouseUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
        }
        catalogViewModel?.let { vm ->
            launch {
                vm.effects.collect { effect ->
                    if (effect is CatalogUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
        }
        outletViewModel?.let { vm ->
            launch {
                vm.effects.collect { effect ->
                    if (effect is OutletUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
        }
        launch {
            profileViewModel.effects.collect { effect ->
                if (effect is ProfileUiEffect.ShowSnackbar) {
                    showQuickSnackbar(effect.message)
                }
            }
        }
    }

    val currentReportSummary = remember(
        ownerViewModel,
        ownerUiState.selectedReportPeriod,
        ownerUiState.reportCustomStartMillis,
        ownerUiState.reportCustomEndMillis,
        ownerUiState.hasFirestoreSync,
        ownerUiState.outlets,
        ownerUiState.reports,
        ownerUiState.reportProducts,
        ownerUiState.expenses,
        ownerUiState.damagedMaterials,
        ownerUiState.materials,
        ownerUiState.products
    ) {
        ownerViewModel?.getReportPeriodSummary(
            period = ownerUiState.selectedReportPeriod,
            customStartMillis = ownerUiState.reportCustomStartMillis,
            customEndMillis = ownerUiState.reportCustomEndMillis
        ) ?: defaultReportPeriodSummary()
    }

    val nestedNavController = rememberNavController()
    val pagerState = rememberPagerState(initialPage = 0) { 4 }

    val onSelectTab: (Int) -> Unit = { tabIndex ->
        coroutineScope.launch {
            pagerState.scrollToPage(tabIndex.coerceIn(0, 3))
        }
    }

    val navItems = remember(userRole) { getNavItemsForRole(userRole) }
    val onOwnerEvent: (OwnerUiEvent) -> Unit = remember(ownerViewModel) {
        { event -> ownerViewModel?.onEvent(event) }
    }
    val onAiChatEvent: (AiChatUiEvent) -> Unit = remember(aiChatViewModel) {
        { event -> aiChatViewModel?.onEvent(event) }
    }
    val onOpenAiChat: () -> Unit = remember(nestedNavController, userRole) {
        {
            if (userRole == Role.OWNER) {
                nestedNavController.navigateSingle(OwnerSubRoutes.AiChat)
            }
        }
    }
    val onWarehouseEvent: (WarehouseUiEvent) -> Unit = remember(warehouseViewModel) {
        { event -> warehouseViewModel?.onEvent(event) }
    }
    val onProfileEvent: (ProfileUiEvent) -> Unit = remember(profileViewModel) {
        { event -> profileViewModel.onEvent(event) }
    }
    val onNotificationEvent: (NotificationUiEvent) -> Unit = remember(notificationViewModel) {
        { event -> notificationViewModel.onEvent(event) }
    }
    val onOpenNotifications: () -> Unit = remember(nestedNavController) {
        { nestedNavController.navigateSingle(OwnerSubRoutes.Notification) }
    }
    val onHandleNotificationClick: (NotificationItemUi) -> Unit = { notif ->
        onNotificationEvent(NotificationUiEvent.MarkAsRead(notif.id))
        when (userRole) {
            Role.OWNER -> {
                if (!notif.targetReportId.isNullOrBlank()) {
                    nestedNavController.navigateSingle(
                        OwnerSubRoutes.DetailReport(
                            period = ownerUiState.selectedReportPeriod,
                            reportId = notif.targetReportId
                        )
                    )
                } else if (!notif.targetOutletId.isNullOrBlank()) {
                    nestedNavController.navigateSingle(OwnerSubRoutes.DetailOutlet(notif.targetOutletId))
                } else {
                    nestedNavController.popBackStack(OwnerSubRoutes.TabsRoot, inclusive = false)
                }
            }
            Role.WAREHOUSE -> {
                nestedNavController.popBackStack(OwnerSubRoutes.TabsRoot, inclusive = false)
                when (notif.type) {
                    NotificationType.DISTRIBUTION_REQUESTED,
                    NotificationType.DISTRIBUTION_REQUEST_CANCELLED -> {
                        onWarehouseEvent(WarehouseUiEvent.SelectDistributionTab(WarehouseDistributionTab.ADDITIONAL))
                        onWarehouseEvent(WarehouseUiEvent.SelectAdditionalSubTab(AdditionalDistributionSubTab.UNCONFIRMED))
                        onSelectTab(2)
                    }
                    NotificationType.DISTRIBUTION_CONFIRMED,
                    NotificationType.DISTRIBUTION_ISSUE -> {
                        onWarehouseEvent(WarehouseUiEvent.SelectDistributionTab(WarehouseDistributionTab.HISTORY))
                        onSelectTab(2)
                    }
                    else -> {
                        onWarehouseEvent(WarehouseUiEvent.SelectDistributionTab(WarehouseDistributionTab.ROUTINE))
                        onSelectTab(2)
                    }
                }
            }
            Role.OUTLET -> {
                nestedNavController.popBackStack(OwnerSubRoutes.TabsRoot, inclusive = false)
                when (notif.type) {
                    NotificationType.DISTRIBUTION_ARRIVED -> {
                        if (!notif.targetDistributionId.isNullOrBlank()) {
                            outletViewModel?.onEvent(OutletUiEvent.OpenConfirmDistribution(notif.targetDistributionId))
                        } else {
                            outletViewModel?.onEvent(OutletUiEvent.SelectStockFilter(OutletStockFilter.NEED_CONFIRM))
                        }
                        onSelectTab(1)
                    }
                    NotificationType.DISTRIBUTION_SENT,
                    NotificationType.DISTRIBUTION_REJECTED -> {
                        val filter = if (notif.type == NotificationType.DISTRIBUTION_SENT) {
                            OutletStockFilter.NEED_CONFIRM
                        } else {
                            OutletStockFilter.DONE
                        }
                        outletViewModel?.onEvent(OutletUiEvent.SelectStockFilter(filter))
                        onSelectTab(1)
                    }
                    NotificationType.REPORT_REJECTED -> {
                        if (!notif.targetReportId.isNullOrBlank()) {
                            outletViewModel?.onEvent(OutletUiEvent.LoadExistingReportForEdit(notif.targetReportId))
                        }
                        onSelectTab(2)
                    }
                    NotificationType.REPORT_APPROVED -> {
                        onSelectTab(2)
                    }
                    else -> {
                        onSelectTab(0)
                    }
                }
            }
        }
    }

    LaunchedEffect(pendingPushPayload, userRole) {
        val payload = pendingPushPayload ?: return@LaunchedEffect
        if (payload.isAnomalySummary) {
            onOpenNotifications()
        } else {
            onHandleNotificationClick(
                NotificationItemUi(
                    id = payload.notificationId,
                    title = "",
                    description = "",
                    timeLabel = "",
                    type = payload.type,
                    isRead = false,
                    targetOutletId = payload.targetOutletId,
                    targetReportId = payload.targetReportId,
                    targetDistributionId = payload.targetDistributionId
                )
            )
        }
        onConsumePushPayload()
    }

    Box(modifier = modifier.fillMaxSize()) {
    NavHost(
        navController = nestedNavController,
        startDestination = OwnerSubRoutes.TabsRoot,
        modifier = Modifier.fillMaxSize(),
        enterTransition = {
            slideInHorizontally(tween(300, easing = SmoothSlideEasing)) { it }
        },
        exitTransition = {
            slideOutHorizontally(tween(300, easing = SmoothSlideEasing)) { -it / 4 }
        },
        popEnterTransition = {
            slideInHorizontally(tween(280, easing = SmoothSlideEasing)) { -it / 4 }
        },
        popExitTransition = {
            slideOutHorizontally(tween(280, easing = SmoothSlideEasing)) { it }
        },
        predictivePopEnterTransition = { swipeEdge ->
            slideInHorizontally { if (swipeEdge == 0) -it / 8 else it / 8 } +
                scaleIn(initialScale = 0.96f)
        },
        predictivePopExitTransition = { swipeEdge ->
            scaleOut(
                targetScale = 0.88f,
                transformOrigin = TransformOrigin(if (swipeEdge == 0) 0.72f else 0.28f, 0.5f)
            ) + slideOutHorizontally { if (swipeEdge == 0) it / 8 else -it / 8 }
        }
    ) {
        composable<OwnerSubRoutes.TabsRoot> {
            val isNotOnFirstTab by remember(pagerState) {
                derivedStateOf { pagerState.targetPage != 0 }
            }
            BackHandler(enabled = isNotOnFirstTab) {
                coroutineScope.launch {
                    pagerState.scrollToPage(0)
                }
            }

            Scaffold(
                bottomBar = {
                    BottomNavigationBar(
                        items = navItems,
                        selectedPageIndex = pagerState.targetPage,
                        onPageSelected = { index ->
                            if (pagerState.targetPage != index) {
                                coroutineScope.launch {
                                    pagerState.scrollToPage(index)
                                }
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (userRole == Role.OWNER) {
                        AIFab(onClick = onOpenAiChat)
                    }
                }
            ) { innerPadding ->
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) { pageIndex ->
                    RoleTabContent(
                        role = userRole,
                        pageIndex = pageIndex,
                        navController = nestedNavController,
                        onLogout = onLogout,
                        userEmail = userEmail,
                        ownerUiState = ownerUiState,
                        reportSummary = currentReportSummary,
                        onOwnerEvent = onOwnerEvent,
                        warehouseUiState = warehouseUiState,
                        warehouseEffects = warehouseViewModel?.effects ?: emptyFlow(),
                        onWarehouseEvent = onWarehouseEvent,
                        catalogUiState = catalogUiState,
                        catalogEffects = catalogViewModel?.effects ?: emptyFlow(),
                        onCatalogEvent = { event -> catalogViewModel?.onEvent(event) },
                        outletUiState = outletUiState,
                        outletEffects = outletViewModel?.effects ?: emptyFlow(),
                        onOutletEvent = { event -> outletViewModel?.onEvent(event) },
                        profileUiState = profileUiState,
                        onProfileEvent = onProfileEvent,
                        unreadNotificationCount = notificationUiState.unreadCount,
                        onOpenNotifications = onOpenNotifications,
                        onSelectTab = onSelectTab
                    )
                }
            }
        }

        composable<OwnerSubRoutes.OutletList> {
            PredictiveBackScreenContainer {
                OutletScreen(
                    navController = nestedNavController,
                    uiState = ownerUiState,
                    onEvent = onOwnerEvent,
                    unreadNotificationCount = notificationUiState.unreadCount,
                    onNotificationClick = onOpenNotifications,
                    onOutletClick = { outletId ->
                        nestedNavController.navigateSingle(OwnerSubRoutes.DetailOutlet(outletId))
                    },
                    onAddOutletClick = {
                        nestedNavController.navigateSingle(
                            route = OwnerSubRoutes.AddOutlet,
                            beforeNavigate = { onOwnerEvent(OwnerUiEvent.ResetAddOutletForm) }
                        )
                    },
                    onStaffClick = { userId ->
                        nestedNavController.navigateSingle(OwnerSubRoutes.DetailStaff(userId))
                    },
                    onAddStaffAccountClick = {
                        nestedNavController.navigateSingle(
                            route = OwnerSubRoutes.AddUser(null),
                            beforeNavigate = { onOwnerEvent(OwnerUiEvent.InitAddUserForm(null)) }
                        )
                    },
                    isStandaloneListScreen = true,
                    onBackClick = { nestedNavController.popBackStackSafe() }
                )
            }
        }

        composable<OwnerSubRoutes.DetailOutlet> { backStackEntry ->
            val route = backStackEntry.toRoute<OwnerSubRoutes.DetailOutlet>()
            PredictiveBackScreenContainer {
                OwnerDetailOutletScreen(
                    navController = nestedNavController,
                    outletId = route.outletId,
                    uiState = ownerUiState,
                    onEvent = onOwnerEvent,
                    onEditOutletClick = { outletId ->
                        nestedNavController.navigateSingle(
                            route = OwnerSubRoutes.AddOutlet,
                            beforeNavigate = { onOwnerEvent(OwnerUiEvent.StartEditOutlet(outletId)) }
                        )
                    },
                    onReportClick = { reportId ->
                        nestedNavController.navigateSingle(
                            OwnerSubRoutes.DetailReport(
                                period = ownerUiState.selectedReportPeriod,
                                reportId = reportId
                            )
                        )
                    }
                )
            }
        }

        composable<OwnerSubRoutes.DetailStaff> { backStackEntry ->
            val route = backStackEntry.toRoute<OwnerSubRoutes.DetailStaff>()
            PredictiveBackScreenContainer {
                OwnerDetailStaffScreen(
                    navController = nestedNavController,
                    userId = route.userId,
                    uiState = ownerUiState,
                    onEvent = onOwnerEvent,
                    onOutletClick = { outletId ->
                        nestedNavController.navigateSingle(OwnerSubRoutes.DetailOutlet(outletId))
                    }
                )
            }
        }

        composable<OwnerSubRoutes.AddOutlet> {
            PredictiveBackScreenContainer {
                AddOutletScreen(
                    navController = nestedNavController,
                    uiState = ownerUiState,
                    effects = ownerViewModel?.effects ?: emptyFlow(),
                    onEvent = onOwnerEvent,
                    onAddNewUserClick = {
                        nestedNavController.navigateSingle(
                            route = OwnerSubRoutes.AddUser(null),
                            beforeNavigate = { onOwnerEvent(OwnerUiEvent.InitAddUserForm(null)) }
                        )
                    }
                )
            }
        }

        composable<OwnerSubRoutes.AddUser> { backStackEntry ->
            val route = backStackEntry.toRoute<OwnerSubRoutes.AddUser>()
            PredictiveBackScreenContainer {
                AddUserScreen(
                    navController = nestedNavController,
                    preselectedOutletId = route.preselectedOutletId,
                    uiState = ownerUiState,
                    effects = ownerViewModel?.effects ?: emptyFlow(),
                    onEvent = onOwnerEvent
                )
            }
        }

        composable<OwnerSubRoutes.DetailReport> { backStackEntry ->
            val route = backStackEntry.toRoute<OwnerSubRoutes.DetailReport>()
            val activePeriod = if (route.reportId == null) ownerUiState.selectedReportPeriod else route.period
            val periodSummary = remember(
                ownerViewModel,
                activePeriod,
                ownerUiState.reportCustomStartMillis,
                ownerUiState.reportCustomEndMillis,
                ownerUiState.hasFirestoreSync,
                ownerUiState.outlets,
                ownerUiState.reports,
                ownerUiState.reportProducts,
                ownerUiState.expenses,
                ownerUiState.damagedMaterials,
                ownerUiState.materials,
                ownerUiState.products
            ) {
                ownerViewModel?.getReportPeriodSummary(
                    period = activePeriod,
                    customStartMillis = ownerUiState.reportCustomStartMillis,
                    customEndMillis = ownerUiState.reportCustomEndMillis
                ) ?: defaultReportPeriodSummary()
            }
            val singleReport = remember(ownerUiState, route.reportId) {
                route.reportId?.let { buildSingleReportDetail(ownerUiState, it) }
            }
            val csvDataset = remember(
                ownerUiState.reports,
                ownerUiState.reportProducts,
                ownerUiState.expenses,
                ownerUiState.damagedMaterials,
                ownerUiState.outlets,
                ownerUiState.products,
                ownerUiState.materials,
                ownerUiState.users
            ) {
                CsvExportDataset(
                    reports = ownerUiState.reports,
                    reportProducts = ownerUiState.reportProducts,
                    expenses = ownerUiState.expenses,
                    damagedMaterials = ownerUiState.damagedMaterials,
                    outlets = ownerUiState.outlets,
                    products = ownerUiState.products,
                    materials = ownerUiState.materials,
                    users = ownerUiState.users
                )
            }
            PredictiveBackScreenContainer {
                OwnerDetailReportScreen(
                    navController = nestedNavController,
                    reportSummary = periodSummary,
                    singleReport = singleReport,
                    selectedPeriod = activePeriod,
                    customStartMillis = ownerUiState.reportCustomStartMillis,
                    customEndMillis = ownerUiState.reportCustomEndMillis,
                    onPeriodSelected = if (route.reportId == null) {
                        { period -> onOwnerEvent(OwnerUiEvent.ReportPeriodSelected(period)) }
                    } else {
                        null
                    },
                    onCustomRangeSelected = if (route.reportId == null) {
                        { startMs, endMs -> onOwnerEvent(OwnerUiEvent.ReportCustomRangeSelected(startMs, endMs)) }
                    } else {
                        null
                    },
                    isActionLoading = ownerUiState.isReviewActionLoading,
                    onApproveReport = { reportId, note ->
                        onOwnerEvent(OwnerUiEvent.ApproveDailyReport(reportId, note))
                    },
                    onRejectReport = { reportId, reason ->
                        onOwnerEvent(OwnerUiEvent.RejectDailyReport(reportId, reason))
                    },
                    csvDataset = csvDataset,
                    exportedByName = ownerUiState.ownerName
                )
            }
        }

        composable<OwnerSubRoutes.Catalog> {
            val routeCatalogVm: CatalogViewModel = viewModel(factory = appContainer.viewModelFactory)
            val routeCatalogState by routeCatalogVm.state.collectAsStateWithLifecycle()
            LaunchedEffect(routeCatalogVm) {
                routeCatalogVm.effects.collect { effect ->
                    if (effect is CatalogUiEffect.ShowSnackbar) {
                        showQuickSnackbar(effect.message)
                    }
                }
            }
            PredictiveBackScreenContainer {
                GudangStockScreen(
                    navController = nestedNavController,
                    uiState = routeCatalogState,
                    effects = routeCatalogVm.effects,
                    onEvent = routeCatalogVm::onEvent,
                    roleEyebrow = if (userRole == Role.WAREHOUSE) "Admin Gudang" else "Owner",
                    unreadNotificationCount = notificationUiState.unreadCount,
                    onNotificationClick = onOpenNotifications,
                    isStandaloneScreen = true,
                    onBackClick = { nestedNavController.popBackStackSafe() }
                )
            }
        }

        composable<OwnerSubRoutes.Notification> {
            val outletEyebrow = outletUiState.assignedOutlet?.let { outlet ->
                if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
            }
            PredictiveBackScreenContainer {
                OwnerNotificationScreen(
                    navController = nestedNavController,
                    uiState = notificationUiState,
                    roleEyebrow = if (userRole == Role.OUTLET) outletEyebrow else null,
                    onEvent = onNotificationEvent,
                    onNotificationClick = onHandleNotificationClick
                )
            }
        }

        composable<OwnerSubRoutes.CreateDistribution> {
            PredictiveBackScreenContainer {
                CreateDistributionScreen(
                    navController = nestedNavController,
                    uiState = warehouseUiState,
                    effects = warehouseViewModel?.effects ?: emptyFlow(),
                    onEvent = onWarehouseEvent
                )
            }
        }

        composable<OwnerSubRoutes.AiChat> {
            if (userRole != Role.OWNER) {
                LaunchedEffect(Unit) {
                    nestedNavController.popBackStackSafe()
                }
            } else {
                val aiChatUiState = aiChatViewModel?.state?.collectAsStateWithLifecycle()?.value ?: AiChatUiState()
                PredictiveBackScreenContainer {
                    AiChatScreen(
                        uiState = aiChatUiState,
                        onEvent = onAiChatEvent,
                        onBackClick = { nestedNavController.popBackStackSafe() }
                    )
                }
            }
        }
    }

    OutletArrivedReminderHost(
        isEnabled = userRole == Role.OUTLET,
        arrivedDistributions = outletUiState.arrivedDistributions,
        onConfirmNow = { distId ->
            outletViewModel?.onEvent(OutletUiEvent.OpenConfirmDistribution(distId))
            nestedNavController.popBackStack(OwnerSubRoutes.TabsRoot, inclusive = false)
            onSelectTab(1)
        }
    )

    SBNotificationToastHost(
        toasts = notificationUiState.activeToasts,
        onToastClick = onHandleNotificationClick,
        onDismissToast = { notifId ->
            onNotificationEvent(NotificationUiEvent.DismissToast(notifId))
        },
        modifier = Modifier.align(Alignment.TopCenter)
    )

    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 76.dp)
    ) { data ->
        SBSnackbar(data = data)
    }
    }
}
