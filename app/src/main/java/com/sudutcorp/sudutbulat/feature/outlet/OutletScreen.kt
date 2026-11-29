package com.sudutcorp.sudutbulat.feature.outlet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBEmptyStateCard
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.SBSortDropdownButton
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.SortDirection
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.owner.OutletSortField
import com.sudutcorp.sudutbulat.feature.owner.OutletTabMode
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState

@Composable
fun OutletScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OwnerUiState = OwnerUiState(),
    onEvent: (OwnerUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    onOutletClick: (String) -> Unit = {},
    onAddOutletClick: () -> Unit = {},
    onStaffClick: (String) -> Unit = {},
    onAddStaffAccountClick: () -> Unit = {},
    isStandaloneListScreen: Boolean = false,
    onBackClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val activeTab = if (isStandaloneListScreen) OutletTabMode.OUTLET_LIST else uiState.outletTabMode

    val outletQuery = uiState.outletSearchQuery.trim().lowercase()
    val filteredOutlets = remember(uiState.outletItems, outletQuery, uiState.outletFilter) {
        uiState.outletItems.filter { item ->
            val matchesFilter = when (uiState.outletFilter) {
                "Buka" -> item.isOpen
                "Tutup" -> !item.isOpen
                else -> true
            }
            val matchesQuery = outletQuery.isBlank() ||
                item.name.lowercase().contains(outletQuery) ||
                item.displayName.lowercase().contains(outletQuery) ||
                item.address.lowercase().contains(outletQuery) ||
                item.staffNames.any { it.lowercase().contains(outletQuery) }
            matchesFilter && matchesQuery
        }
    }

    val staffQuery = uiState.staffSearchQuery.trim().lowercase()
    val filteredStaff = remember(uiState.staffItems, staffQuery, uiState.staffRoleFilter) {
        uiState.staffItems.filter { staff ->
            val matchesRole = when (uiState.staffRoleFilter) {
                "Outlet" -> staff.role == Role.OUTLET
                "Gudang" -> staff.role == Role.WAREHOUSE
                "Owner" -> staff.role == Role.OWNER
                else -> true
            }
            val matchesQuery = staffQuery.isBlank() ||
                staff.name.lowercase().contains(staffQuery) ||
                staff.email.lowercase().contains(staffQuery) ||
                (staff.outletName?.lowercase()?.contains(staffQuery) == true)
            matchesRole && matchesQuery
        }
    }

    val headerTitle = when (activeTab) {
        OutletTabMode.PERFORMANCE -> "Outlet"
        OutletTabMode.OUTLET_LIST -> "Daftar outlet"
        OutletTabMode.STAFF_LIST -> "Daftar staf"
    }

    if (activeTab == OutletTabMode.OUTLET_LIST) {
        val filterOptions = listOf(
            "Semua" to "Semua ${uiState.outletItems.size}",
            "Buka" to "Buka ${uiState.openOutletsCount}",
            "Tutup" to "Tutup ${uiState.closedOutletsCount}"
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = modifier
                .fillMaxSize()
                .background(Color.White)
                .then(
                    if (isStandaloneListScreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier
                )
                .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 88.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(
                key = "outlet_grid_header",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "header"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SBPageHeader(
                        eyebrow = "Owner",
                        title = headerTitle,
                        unreadNotificationCount = unreadNotificationCount,
                        onNotificationClick = onNotificationClick,
                        onBackClick = if (isStandaloneListScreen) onBackClick else null
                    )

                    if (!isStandaloneListScreen) {
                        SBSegmentedTabs(
                            options = OutletTabMode.entries,
                            selected = activeTab,
                            labelOf = { it.label },
                            onSelected = { onEvent(OwnerUiEvent.OutletTabSelected(it)) }
                        )
                    }

                    SBSearchBar(
                        query = uiState.outletSearchQuery,
                        onQueryChange = { onEvent(OwnerUiEvent.OutletSearchChanged(it)) },
                        placeholder = "Cari outlet atau nama staf..."
                    )
                }
            }

            item(
                key = "outlet_grid_filters",
                span = { GridItemSpan(maxLineSpan) },
                contentType = "filters"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SBFilterChipRow(
                        options = filterOptions,
                        selectedKey = uiState.outletFilter,
                        onSelected = { onEvent(OwnerUiEvent.OutletFilterSelected(it)) }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filteredOutlets.size} outlet terdaftar",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SBSortDropdownButton(
                                fields = OutletSortField.entries,
                                selectedField = uiState.outletSortField,
                                isDescending = uiState.outletSortDirection == SortDirection.DESC,
                                labelOf = { it.label },
                                isAlphaField = { it == OutletSortField.NAME },
                                defaultDescendingFor = { it != OutletSortField.NAME },
                                onSelectSort = { field, isDesc ->
                                    val dir = if (isDesc) SortDirection.DESC else SortDirection.ASC
                                    onEvent(OwnerUiEvent.OutletSortChanged(field, dir))
                                }
                            )

                            TextButton(
                                onClick = onAddOutletClick,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text(
                                    text = "+ Tambah",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Primary_550
                                )
                            }
                        }
                    }
                }
            }

            if (filteredOutlets.isEmpty()) {
                item(
                    key = "outlet_grid_empty",
                    span = { GridItemSpan(maxLineSpan) },
                    contentType = "empty_state"
                ) {
                    SBEmptyStateCard(
                        iconRes = R.drawable.ic_store,
                        title = "Outlet belum ditemukan",
                        subtitle = "Belum ada outlet yang cocok dengan pencarian atau filter.",
                        actionLabel = "Tambah outlet",
                        onActionClick = onAddOutletClick
                    )
                }
            } else {
                items(
                    items = filteredOutlets,
                    key = { it.id },
                    contentType = { "outlet_card" }
                ) { outlet ->
                    val onCardClick = remember(outlet.id) { { onOutletClick(outlet.id) } }
                    OutletGridCard(
                        outlet = outlet,
                        onClick = onCardClick
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .then(
                if (isStandaloneListScreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier
            )
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SBPageHeader(
            eyebrow = "Owner",
            title = headerTitle,
            unreadNotificationCount = unreadNotificationCount,
            onNotificationClick = onNotificationClick,
            onBackClick = if (isStandaloneListScreen) onBackClick else null
        )

        if (!isStandaloneListScreen) {
            SBSegmentedTabs(
                options = OutletTabMode.entries,
                selected = activeTab,
                labelOf = { it.label },
                onSelected = { onEvent(OwnerUiEvent.OutletTabSelected(it)) }
            )
        }

        if (activeTab == OutletTabMode.STAFF_LIST) {
            SBSearchBar(
                query = uiState.staffSearchQuery,
                onQueryChange = { onEvent(OwnerUiEvent.StaffSearchChanged(it)) },
                placeholder = "Cari nama staf, email, atau outlet..."
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SBFilterChipRow(
                    options = listOf("Semua" to "Semua", "Outlet" to "Outlet", "Gudang" to "Gudang"),
                    selectedKey = uiState.staffRoleFilter,
                    onSelected = { onEvent(OwnerUiEvent.StaffRoleFilterSelected(it)) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredStaff.size} pengguna terdaftar",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    TextButton(
                        onClick = onAddStaffAccountClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "+ Tambah akun",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                    }
                }
            }

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column {
                    filteredStaff.forEachIndexed { index, staff ->
                        StaffDirectoryRow(
                            staff = staff,
                            onClick = { onStaffClick(staff.id) }
                        )
                        if (index < filteredStaff.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                        }
                    }
                }
            }
        } else {
            val filterOptions = listOf(
                "Semua" to "Semua",
                "Buka" to "Buka",
                "Tutup" to "Tutup"
            )

            SBSearchBar(
                query = uiState.outletSearchQuery,
                onQueryChange = { onEvent(OwnerUiEvent.OutletSearchChanged(it)) },
                placeholder = "Cari outlet..."
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SBFilterChipRow(
                    options = filterOptions,
                    selectedKey = uiState.outletFilter,
                    onSelected = { onEvent(OwnerUiEvent.OutletFilterSelected(it)) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredOutlets.size} outlet aktif",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    SBSortDropdownButton(
                        fields = OutletSortField.entries,
                        selectedField = uiState.outletSortField,
                        isDescending = uiState.outletSortDirection == SortDirection.DESC,
                        labelOf = { it.label },
                        isAlphaField = { it == OutletSortField.NAME },
                        defaultDescendingFor = { it != OutletSortField.NAME },
                        onSelectSort = { field, isDesc ->
                            val dir = if (isDesc) SortDirection.DESC else SortDirection.ASC
                            onEvent(OwnerUiEvent.OutletSortChanged(field, dir))
                        }
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                filteredOutlets.forEach { outlet ->
                    OutletSummaryCard(
                        name = outlet.displayName,
                        address = outlet.address,
                        revenue = formatRupiah(outlet.revenue),
                        sold = "${outlet.piecesSold} pcs",
                        progress = outlet.targetProgress,
                        targetText = outlet.targetPercentText,
                        isOpen = outlet.isOpen,
                        photoUrl = outlet.photoUrl,
                        onClick = { onOutletClick(outlet.id) }
                    )
                }
            }
        }
    }
}
