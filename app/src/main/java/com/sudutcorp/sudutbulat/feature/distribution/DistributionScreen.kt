package com.sudutcorp.sudutbulat.feature.distribution

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBDatePickerDialog
import com.sudutcorp.sudutbulat.core.components.SBEmptyStateCard
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBOutletFilterBottomSheet
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.SBSortDropdownButton
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.ui.theme.SudutBulatTheme
import com.sudutcorp.sudutbulat.core.util.SortDirection
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.navigation.OwnerSubRoutes
import com.sudutcorp.sudutbulat.navigation.navigateSingle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistributionScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: WarehouseUiState = WarehouseUiState(),
    effects: Flow<WarehouseUiEffect> = emptyFlow(),
    onEvent: (WarehouseUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val gridState = rememberLazyGridState()

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showOutletFilterSheet by rememberSaveable { mutableStateOf(false) }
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

    val activeTab = uiState.selectedTab
    val activeFilter = uiState.filterFor(activeTab)
    val isHistoryTab = activeTab == WarehouseDistributionTab.HISTORY
    val isRoutineTab = activeTab == WarehouseDistributionTab.ROUTINE
    val isAdditionalTab = activeTab == WarehouseDistributionTab.ADDITIONAL

    val statusChipOptions = remember(activeTab, activeFilter.additionalSubTab) {
        DistributionStatusFilter
            .optionsForTab(activeTab, activeFilter.additionalSubTab)
            .map { it.name to it.label }
    }

    val selectedOutletFilterName = remember(activeFilter.selectedOutletId, uiState.outlets) {
        activeFilter.selectedOutletId?.let { id ->
            uiState.outlets.firstOrNull { it.id == id }?.let { outlet ->
                if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
            }
        }
    }

    val filteredCards = remember(uiState.distributionCards, activeTab, activeFilter) {
        filterAndSortDistributions(
            cards = uiState.distributionCards,
            tab = activeTab,
            filter = activeFilter
        )
    }

    val filteredPendingOutlets = remember(uiState.outletsPendingMorning, activeTab, activeFilter) {
        if (isRoutineTab) {
            filterPendingMorningOutlets(uiState.outletsPendingMorning, activeFilter)
        } else {
            emptyList()
        }
    }

    val totalResultCount = if (isRoutineTab && activeFilter.statusFilter == DistributionStatusFilter.NOT_SENT) {
        filteredPendingOutlets.size
    } else {
        filteredCards.size
    }

    val defaultCreateType = if (activeTab == WarehouseDistributionTab.ADDITIONAL) {
        DistributionType.ADDITIONAL
    } else {
        DistributionType.ROUTINE
    }

    val openCreateSheet: (String?, DistributionType) -> Unit = remember(navController, onEvent) {
        { outletId, type ->
            navController.navigateSingle(
                route = OwnerSubRoutes.CreateDistribution,
                beforeNavigate = {
                    onEvent(WarehouseUiEvent.InitCreateForm(preselectedOutletId = outletId, defaultType = type))
                }
            )
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        state = gridState,
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "dist_header", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            SBPageHeader(
                eyebrow = "Admin Gudang",
                title = "Distribusi",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick
            )
        }

        item(key = "dist_tabs", span = { GridItemSpan(maxLineSpan) }, contentType = "tabs") {
            SBSegmentedTabs(
                options = WarehouseDistributionTab.entries,
                selected = activeTab,
                labelOf = { tab ->
                    if (tab == WarehouseDistributionTab.ADDITIONAL && uiState.todayPendingAdditionalCount > 0) {
                        "${tab.label} (${uiState.todayPendingAdditionalCount})"
                    } else {
                        tab.label
                    }
                },
                onSelected = { onEvent(WarehouseUiEvent.SelectDistributionTab(it)) }
            )
        }

        if (isAdditionalTab) {
            item(key = "dist_additional_subtabs", span = { GridItemSpan(maxLineSpan) }, contentType = "subtabs") {
                SBSegmentedTabs(
                    options = AdditionalDistributionSubTab.entries,
                    selected = activeFilter.additionalSubTab,
                    labelOf = { subTab ->
                        if (subTab == AdditionalDistributionSubTab.UNCONFIRMED && uiState.todayPendingAdditionalCount > 0) {
                            "${subTab.label} (${uiState.todayPendingAdditionalCount})"
                        } else {
                            subTab.label
                        }
                    },
                    onSelected = { onEvent(WarehouseUiEvent.SelectAdditionalSubTab(it)) }
                )
            }
        }

        if (isRoutineTab) {
            item(key = "dist_routine_progress", span = { GridItemSpan(maxLineSpan) }, contentType = "progress") {
                RoutineProgressCard(
                    completedCount = uiState.outletsCompletedMorningCount,
                    totalActiveCount = uiState.activeOutlets.size,
                    pendingCount = uiState.outletsPendingMorning.size,
                    onManagePresets = { showOutletPresetListSheet = true },
                    onQuickCreate = { openCreateSheet(null, DistributionType.ROUTINE) }
                )
            }
        }

        item(key = "dist_search_row", span = { GridItemSpan(maxLineSpan) }, contentType = "search") {
            val hasSelectedDate = isHistoryTab && activeFilter.selectedDateMillis != null
            val hasSelectedOutlet = activeFilter.selectedOutletId != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SBSearchBar(
                    query = activeFilter.searchQuery,
                    onQueryChange = { onEvent(WarehouseUiEvent.UpdateSearchQuery(activeTab, it)) },
                    placeholder = when (activeTab) {
                        WarehouseDistributionTab.ROUTINE -> "Cari outlet atau bahan hari ini..."
                        WarehouseDistributionTab.ADDITIONAL -> "Cari permintaan atau catatan..."
                        WarehouseDistributionTab.HISTORY -> "Cari outlet, bahan, atau pembuat..."
                    },
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    onClick = { showOutletFilterSheet = true },
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasSelectedOutlet) SBColor.Primary_100 else Color.White,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (hasSelectedOutlet) SBColor.Primary_550 else SBColor.Grey_200
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_store),
                            contentDescription = "Filter outlet distribusi",
                            tint = if (hasSelectedOutlet) SBColor.Primary_550 else SBColor.Grey_600,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (isHistoryTab) {
                    Surface(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.size(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasSelectedDate) SBColor.Primary_100 else Color.White,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (hasSelectedDate) SBColor.Primary_550 else SBColor.Grey_200
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(id = R.drawable.calendar),
                                contentDescription = "Filter tanggal distribusi",
                                tint = if (hasSelectedDate) SBColor.Primary_550 else SBColor.Grey_600,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        if (selectedOutletFilterName != null || (isHistoryTab && activeFilter.selectedDateMillis != null)) {
            item(key = "dist_active_filter_chips", span = { GridItemSpan(maxLineSpan) }, contentType = "active_chips") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedOutletFilterName != null) {
                        FilterChip(
                            selected = true,
                            onClick = { onEvent(WarehouseUiEvent.SelectOutletFilter(activeTab, null)) },
                            label = {
                                Text(
                                    text = "$selectedOutletFilterName  ✕",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            shape = RoundedCornerShape(9.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SBColor.Primary_100,
                                selectedLabelColor = SBColor.Primary_550
                            ),
                            border = BorderStroke(1.dp, SBColor.Primary_200)
                        )
                    }
                    if (isHistoryTab && activeFilter.selectedDateMillis != null) {
                        val dateLabel = remember(activeFilter.selectedDateMillis) {
                            formatDistributionUtcDate(activeFilter.selectedDateMillis)
                        }
                        FilterChip(
                            selected = true,
                            onClick = { onEvent(WarehouseUiEvent.SelectHistoryDate(null)) },
                            label = {
                                Text(
                                    text = "Tanggal: $dateLabel  ✕",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            shape = RoundedCornerShape(9.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SBColor.Primary_100,
                                selectedLabelColor = SBColor.Primary_550
                            ),
                            border = BorderStroke(1.dp, SBColor.Primary_200)
                        )
                    }
                }
            }
        }

        if (statusChipOptions.isNotEmpty()) {
            item(key = "dist_status_chips", span = { GridItemSpan(maxLineSpan) }, contentType = "status_chips") {
                SBFilterChipRow(
                    options = statusChipOptions,
                    selectedKey = activeFilter.statusFilter.name,
                    onSelected = { key ->
                        val chosen = DistributionStatusFilter.entries.firstOrNull { it.name == key }
                            ?: DistributionStatusFilter.ALL
                        onEvent(WarehouseUiEvent.SelectStatusFilter(activeTab, chosen))
                    }
                )
            }
        }

        item(key = "dist_toolbar", span = { GridItemSpan(maxLineSpan) }, contentType = "toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val unitLabel = when {
                        isRoutineTab && activeFilter.statusFilter == DistributionStatusFilter.NOT_SENT ->
                            "outlet belum dikirim"
                        isAdditionalTab && activeFilter.additionalSubTab == AdditionalDistributionSubTab.UNCONFIRMED ->
                            "permintaan menunggu"
                        else -> "distribusi"
                    }
                    Text(
                        text = "$totalResultCount $unitLabel",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    if (activeFilter.hasActiveFilter) {
                        Text(
                            text = "Reset",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onEvent(WarehouseUiEvent.ResetTabFilters(activeTab)) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SBSortDropdownButton(
                        fields = DistributionSortField.entries,
                        selectedField = activeFilter.sortField,
                        isDescending = activeFilter.sortDirection == SortDirection.DESC,
                        labelOf = { it.label },
                        isAlphaField = { it == DistributionSortField.OUTLET },
                        defaultDescendingFor = {
                            it == DistributionSortField.TIME || it == DistributionSortField.QUANTITY
                        },
                        ascLabelOf = { field ->
                            when (field) {
                                DistributionSortField.TIME -> "Terlama ↑"
                                DistributionSortField.OUTLET -> "A – Z ↑"
                                DistributionSortField.QUANTITY -> "Tersedikit ↑"
                                DistributionSortField.STATUS -> "Prioritas ↑"
                            }
                        },
                        descLabelOf = { field ->
                            when (field) {
                                DistributionSortField.TIME -> "Terbaru ↓"
                                DistributionSortField.OUTLET -> "Z – A ↓"
                                DistributionSortField.QUANTITY -> "Terbanyak ↓"
                                DistributionSortField.STATUS -> "Selesai ↓"
                            }
                        },
                        onSelectSort = { field, isDesc ->
                            onEvent(
                                WarehouseUiEvent.UpdateSort(
                                    tab = activeTab,
                                    field = field,
                                    direction = if (isDesc) SortDirection.DESC else SortDirection.ASC
                                )
                            )
                        }
                    )

                    if (!isRoutineTab) {
                        TextButton(
                            onClick = { openCreateSheet(null, defaultCreateType) },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = "+ Kirim",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }
            }
        }

        if (isRoutineTab && filteredPendingOutlets.isNotEmpty()) {
            item(key = "dist_pending_outlets_header", span = { GridItemSpan(maxLineSpan) }, contentType = "section_label") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Belum dikirim hari ini",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_600
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SBColor.Warning_100
                    ) {
                        Text(
                            text = "${filteredPendingOutlets.size} outlet",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Warning_600,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            items(
                items = filteredPendingOutlets,
                key = { "pending_outlet_${it.id}" },
                contentType = { "pending_outlet" }
            ) { outlet ->
                PendingRoutineOutletCard(
                    outlet = outlet,
                    onSendClick = { openCreateSheet(outlet.id, DistributionType.ROUTINE) },
                    onEditPresetClick = { editingPresetOutletId = outlet.id }
                )
            }

            if (filteredCards.isNotEmpty()) {
                item(key = "dist_routine_sent_header", span = { GridItemSpan(maxLineSpan) }, contentType = "section_label") {
                    Text(
                        text = "Distribusi rutin hari ini",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_600,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        if (filteredCards.isEmpty() && filteredPendingOutlets.isEmpty()) {
            item(key = "dist_empty", span = { GridItemSpan(maxLineSpan) }, contentType = "empty") {
                EmptyDistributionCard(
                    tab = activeTab,
                    hasActiveFilter = activeFilter.hasActiveFilter,
                    onResetFilters = { onEvent(WarehouseUiEvent.ResetTabFilters(activeTab)) },
                    onCreateClick = { openCreateSheet(null, defaultCreateType) }
                )
            }
        } else {
            items(
                items = filteredCards,
                key = { "dist_${activeTab.name}_${it.id}" },
                contentType = { "distribution_card" }
            ) { card ->
                DistributionCardRow(
                    card = card,
                    isActionLoading = uiState.isActionLoading,
                    showTypeBadge = isHistoryTab,
                    showDateInTime = isHistoryTab,
                    onClick = { detailDistributionId = card.id },
                    onApprove = { approvingDistributionId = card.id },
                    onMarkArrived = { onEvent(WarehouseUiEvent.MarkDistributionArrived(card.id)) },
                    onReject = { rejectingDistributionId = card.id }
                )
            }
        }
    }

    if (showOutletFilterSheet) {
        SBOutletFilterBottomSheet(
            title = "Filter berdasarkan outlet",
            subtitle = "Cari nama atau alamat outlet untuk menyaring daftar distribusi.",
            outlets = if (isHistoryTab) uiState.outlets else uiState.activeOutlets,
            selectedOutletId = activeFilter.selectedOutletId,
            showAllOption = true,
            onDismiss = { showOutletFilterSheet = false },
            onSelectOutlet = { chosenId ->
                onEvent(WarehouseUiEvent.SelectOutletFilter(activeTab, chosenId))
                showOutletFilterSheet = false
            }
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

    if (showDatePicker) {
        SBDatePickerDialog(
            initialSelectedDateMillis = uiState.historyFilter.selectedDateMillis,
            onDismiss = { showDatePicker = false },
            onConfirm = { dateMillis ->
                onEvent(WarehouseUiEvent.SelectHistoryDate(dateMillis))
                showDatePicker = false
            },
            onReset = {
                onEvent(WarehouseUiEvent.SelectHistoryDate(null))
                showDatePicker = false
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


@Composable
private fun EmptyDistributionCard(
    tab: WarehouseDistributionTab,
    hasActiveFilter: Boolean,
    onResetFilters: () -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = when {
        hasActiveFilter -> "Tidak ada distribusi yang cocok"
        tab == WarehouseDistributionTab.ROUTINE -> "Belum ada distribusi rutin hari ini"
        tab == WarehouseDistributionTab.ADDITIONAL -> "Belum ada distribusi tambahan hari ini"
        else -> "Belum ada riwayat distribusi"
    }
    val subtitle = if (hasActiveFilter) {
        "Coba ubah kata kunci pencarian, status, atau tanggal filter."
    } else {
        "Buat pengiriman baru ke outlet untuk mulai mencatat distribusi."
    }
    SBEmptyStateCard(
        iconRes = R.drawable.ic_truck,
        title = title,
        subtitle = subtitle,
        actionLabel = when {
            hasActiveFilter -> "Reset filter"
            tab != WarehouseDistributionTab.HISTORY -> "Buat distribusi baru"
            else -> null
        },
        isOutlinedAction = hasActiveFilter,
        onActionClick = when {
            hasActiveFilter -> onResetFilters
            tab != WarehouseDistributionTab.HISTORY -> onCreateClick
            else -> null
        },
        modifier = modifier
    )
}

private fun previewWarehouseUiState(): WarehouseUiState = WarehouseUiState(
    activeOutlets = listOf(
        Outlet(id = "o1", name = "Sudirman", address = "Jl. Jenderal Sudirman"),
        Outlet(id = "o2", name = "Gajah Mada", address = "Jl. Gajah Mada"),
        Outlet(id = "o3", name = "Dr. Mansyur", address = "Jl. Dr. Mansyur, Medan")
    ),
    outletsPendingMorning = listOf(
        Outlet(id = "o3", name = "Dr. Mansyur", address = "Jl. Dr. Mansyur, Medan")
    ),
    outletsCompletedMorningCount = 2,
    todayPendingAdditionalCount = 1,
    distributionCards = listOf(
        DistributionCardUi(
            id = "d1",
            outletId = "o1",
            outletName = "Outlet Sudirman",
            createdByName = "Budi Gudang",
            confirmedByName = "Rina Staf",
            status = DistributionStatus.RECEIVED,
            type = DistributionType.ROUTINE,
            totalQuantity = 870,
            itemsSummary = "Tahu Original (550 pcs), Tahu Pedas (320 pcs)",
            items = listOf(
                DistributionItemDetailUi("i1", "m1", "Tahu Original", "pcs", 550, 550, null),
                DistributionItemDetailUi("i2", "m2", "Tahu Pedas", "pcs", 320, 320, null)
            ),
            timeLabel = "27 Nov, 06.30",
            todayTimeLabel = "06.30",
            sentTimeLabel = "27 Nov, 06.45",
            confirmedTimeLabel = "27 Nov, 07.30",
            createdAtMillis = 1_764_200_000_000L,
            note = "Distribusi rutin pagi dari Gudang Pusat",
            confirmationNote = "Stok diterima lengkap",
            isToday = true
        )
    )
)

@Preview(name = "Phone", device = Devices.PHONE, showBackground = true)
@Preview(name = "Tablet", device = Devices.TABLET, showBackground = true)
@Composable
private fun DistributionScreenPreview() {
    SudutBulatTheme {
        DistributionScreen(
            navController = rememberNavController(),
            uiState = previewWarehouseUiState()
        )
    }
}
