package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBActionBanner
import com.sudutcorp.sudutbulat.core.components.SBConfirmDialog
import com.sudutcorp.sudutbulat.core.components.SBEmptyStateCard
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.feature.outlet.OutletStockFilter
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEffect
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.outlet.filterOutletDistributions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutletStockScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OutletUiState = OutletUiState(),
    effects: Flow<OutletUiEffect> = emptyFlow(),
    onEvent: (OutletUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var confirmingDistId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailDistId by rememberSaveable { mutableStateOf<String?>(null) }
    var cancellingDistId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedFilter = uiState.selectedStockFilter
    val showRequestSheet = uiState.showStockRequestSheet

    LaunchedEffect(uiState.pendingConfirmDistributionId) {
        val targetId = uiState.pendingConfirmDistributionId
        if (!targetId.isNullOrBlank()) {
            confirmingDistId = targetId
            onEvent(OutletUiEvent.OpenConfirmDistribution(null))
        }
    }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                OutletUiEffect.StockRequestSaved -> onEvent(OutletUiEvent.SetStockRequestSheetVisible(false))
                OutletUiEffect.DistributionConfirmed -> {
                    confirmingDistId = null
                    detailDistId = null
                }
                OutletUiEffect.StockRequestCancelled -> {
                    cancellingDistId = null
                    detailDistId = null
                }
                else -> Unit
            }
        }
    }

    val pendingConfirmDists = remember(uiState.distributions) {
        uiState.distributions.filter {
            it.status == DistributionStatus.ARRIVED || it.status == DistributionStatus.SENT
        }.sortedByDescending { it.status == DistributionStatus.ARRIVED }
    }
    val pendingRequestCount = remember(uiState.distributions) {
        uiState.distributions.count { it.status == DistributionStatus.DRAFT }
    }
    val doneCount = remember(uiState.distributions) {
        uiState.distributions.count {
            it.status == DistributionStatus.RECEIVED ||
                it.status == DistributionStatus.PARTIALLY_RECEIVED ||
                it.status == DistributionStatus.NOT_RECEIVED ||
                it.status == DistributionStatus.CANCELLED
        }
    }

    val filterChipOptions = remember(
        uiState.distributions.size,
        pendingConfirmDists.size,
        pendingRequestCount,
        doneCount
    ) {
        listOf(
            OutletStockFilter.ALL.name to "Semua (${uiState.distributions.size})",
            OutletStockFilter.NEED_CONFIRM.name to "Perlu Konfirmasi (${pendingConfirmDists.size})",
            OutletStockFilter.REQUEST.name to "Permintaan ($pendingRequestCount)",
            OutletStockFilter.DONE.name to "Selesai ($doneCount)"
        )
    }

    val filteredDistributions = remember(uiState.distributions, selectedFilter, searchQuery) {
        filterOutletDistributions(uiState.distributions, selectedFilter, searchQuery)
    }

    val hasActiveFilter = selectedFilter != OutletStockFilter.ALL || searchQuery.isNotBlank()
    val eyebrow = uiState.assignedOutlet?.let { outlet ->
        if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
    } ?: "Staf Outlet"
    val initials = buildInitials(uiState.staffName)

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "outlet_stock_header", contentType = "header") {
            SBPageHeader(
                eyebrow = eyebrow,
                title = "Stok & Distribusi",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick
            )
        }

        if (pendingConfirmDists.isNotEmpty()) {
            item(key = "outlet_stock_pending_banner", contentType = "pending_banner") {
                val latest = pendingConfirmDists.first()
                PendingConfirmBanner(
                    pendingCount = pendingConfirmDists.size,
                    subtitle = if (pendingConfirmDists.size == 1) {
                        "${latest.type.label} • ${latest.timeLabel} (${latest.items.size} bahan)"
                    } else {
                        "Terbaru: ${latest.type.label} • ${latest.timeLabel}"
                    },
                    onActionClick = {
                        if (pendingConfirmDists.size == 1) {
                            confirmingDistId = latest.id
                        } else {
                            onEvent(OutletUiEvent.SelectStockFilter(OutletStockFilter.NEED_CONFIRM))
                        }
                    }
                )
            }
        }

        item(key = "outlet_stock_request_cta", contentType = "cta") {
            Button(
                onClick = { onEvent(OutletUiEvent.SetStockRequestSheetVisible(true)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SBColor.Primary_550,
                    contentColor = Color.White
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_box),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Ajukan request tambahan stok",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item(key = "outlet_stock_search", contentType = "search") {
            SBSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Cari bahan, catatan, atau pengirim..."
            )
        }

        item(key = "outlet_stock_filters", contentType = "filters") {
            SBFilterChipRow(
                options = filterChipOptions,
                selectedKey = selectedFilter.name,
                onSelected = { name ->
                    val chosen = OutletStockFilter.entries.firstOrNull { it.name == name } ?: OutletStockFilter.ALL
                    onEvent(OutletUiEvent.SelectStockFilter(chosen))
                }
            )
        }

        item(key = "outlet_stock_toolbar", contentType = "toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filteredDistributions.size} distribusi",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                if (hasActiveFilter) {
                    Text(
                        text = "Reset",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                onEvent(OutletUiEvent.SelectStockFilter(OutletStockFilter.ALL))
                                searchQuery = ""
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (filteredDistributions.isEmpty()) {
            item(key = "outlet_stock_empty", contentType = "empty") {
                EmptyOutletStockCard(
                    hasActiveFilter = hasActiveFilter,
                    filter = selectedFilter,
                    onResetFilter = {
                        onEvent(OutletUiEvent.SelectStockFilter(OutletStockFilter.ALL))
                        searchQuery = ""
                    },
                    onRequestClick = { onEvent(OutletUiEvent.SetStockRequestSheetVisible(true)) }
                )
            }
        } else {
            items(
                items = filteredDistributions,
                key = { it.id },
                contentType = { "outlet_distribution_card" }
            ) { dist ->
                OutletDistributionCard(
                    dist = dist,
                    isActionLoading = uiState.isActionLoading,
                    onClick = { detailDistId = dist.id },
                    onConfirmClick = { confirmingDistId = dist.id },
                    onCancelRequestClick = { cancellingDistId = dist.id }
                )
            }
        }
    }

    if (showRequestSheet) {
        StockRequestBottomSheet(
            activeMaterials = uiState.activeMaterials,
            form = uiState.requestForm,
            onDismiss = {
                if (!uiState.requestForm.isSaving) {
                    onEvent(OutletUiEvent.SetStockRequestSheetVisible(false))
                }
            },
            onUpdateQty = { matId, qty -> onEvent(OutletUiEvent.UpdateRequestQty(matId, qty)) },
            onUpdateNote = { onEvent(OutletUiEvent.UpdateRequestNote(it)) },
            onResetForm = { onEvent(OutletUiEvent.ResetStockRequestForm) },
            onSubmit = { onEvent(OutletUiEvent.SubmitStockRequest) }
        )
    }

    val detailDist = detailDistId?.let { id -> uiState.distributions.firstOrNull { it.id == id } }
    if (detailDist != null) {
        OutletDistributionDetailSheet(
            dist = detailDist,
            isActionLoading = uiState.isActionLoading,
            onDismiss = { detailDistId = null },
            onConfirmClick = {
                detailDistId = null
                confirmingDistId = detailDist.id
            },
            onCancelRequestClick = {
                detailDistId = null
                cancellingDistId = detailDist.id
            }
        )
    }

    val confirmingDist = confirmingDistId?.let { id -> uiState.distributions.firstOrNull { it.id == id } }
    if (confirmingDist != null) {
        ConfirmReceiptBottomSheet(
            dist = confirmingDist,
            isActionLoading = uiState.isActionLoading,
            onDismiss = { if (!uiState.isActionLoading) confirmingDistId = null },
            onConfirm = { receivedMap, note, photoBytes ->
                onEvent(OutletUiEvent.ConfirmDistribution(confirmingDist.id, receivedMap, note, photoBytes))
            }
        )
    }

    val cancellingDist = cancellingDistId?.let { id -> uiState.distributions.firstOrNull { it.id == id } }
    if (cancellingDist != null) {
        SBConfirmDialog(
            title = "Batalkan permintaan stok?",
            description = "Permintaan ${cancellingDist.items.size} bahan (${cancellingDist.totalSent} unit) ini akan ditandai batal dan tidak akan diproses Gudang.",
            confirmText = "Ya, Batalkan",
            cancelText = "Kembali",
            iconRes = R.drawable.ic_warning,
            iconBgColor = SBColor.Primary_100,
            iconTint = SBColor.Primary_550,
            onDismiss = { cancellingDistId = null },
            onConfirm = { onEvent(OutletUiEvent.CancelStockRequest(cancellingDist.id)) }
        )
    }
}


@Composable
private fun PendingConfirmBanner(
    pendingCount: Int,
    subtitle: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SBActionBanner(
        iconRes = R.drawable.ic_truck,
        title = "$pendingCount pengiriman menunggu konfirmasi",
        subtitle = subtitle,
        onClick = onActionClick,
        borderColor = SBColor.Warning_600.copy(alpha = 0.25f),
        trailingBadgeText = "Cek",
        subtitleMaxLines = 1,
        modifier = modifier
    )
}

@Composable
private fun EmptyOutletStockCard(
    hasActiveFilter: Boolean,
    filter: OutletStockFilter,
    onResetFilter: () -> Unit,
    onRequestClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = when {
        hasActiveFilter -> "Tidak ada distribusi yang cocok"
        filter == OutletStockFilter.NEED_CONFIRM -> "Semua pengiriman sudah dikonfirmasi"
        else -> "Belum ada riwayat stok & distribusi"
    }
    val subtitle = if (hasActiveFilter) {
        "Coba ubah kata kunci pencarian atau pilih filter status lainnya."
    } else {
        "Pengiriman rutin dari Gudang atau request tambahan stok akan tampil di sini."
    }
    SBEmptyStateCard(
        iconRes = R.drawable.ic_box,
        title = title,
        subtitle = subtitle,
        actionLabel = if (hasActiveFilter) "Reset filter" else "Ajukan request stok",
        isOutlinedAction = hasActiveFilter,
        onActionClick = if (hasActiveFilter) onResetFilter else onRequestClick,
        modifier = modifier
    )
}
