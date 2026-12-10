package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.REPORT_PERIOD_CUSTOM
import com.sudutcorp.sudutbulat.core.components.SBDateRangePickerSheet
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBOutletFilterBottomSheet
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBReportPeriodFilterBar
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.components.formatCustomDateRangeSummary
import com.sudutcorp.sudutbulat.core.export.CsvExportDataset
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiEvent
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState
import com.sudutcorp.sudutbulat.feature.owner.ReportPeriodSummaryUi
import com.sudutcorp.sudutbulat.feature.owner.ReportReviewFilter
import com.sudutcorp.sudutbulat.feature.owner.ReportTabMode
import com.sudutcorp.sudutbulat.feature.owner.filterDailyReports
import com.sudutcorp.sudutbulat.feature.owner.formatUtcDateMillis

@Composable
fun OwnerReportScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OwnerUiState = OwnerUiState(),
    reportSummary: ReportPeriodSummaryUi = defaultReportPeriodSummary(),
    onEvent: (OwnerUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    onSeeDetailClick: (String) -> Unit = {},
    onReportItemClick: (String) -> Unit = {}
) {
    OwnerReportContent(
        modifier = modifier,
        uiState = uiState,
        reportSummary = reportSummary,
        unreadNotificationCount = unreadNotificationCount,
        onEvent = onEvent,
        onNotificationClick = onNotificationClick,
        onSeeDetailClick = { onSeeDetailClick(uiState.selectedReportPeriod) },
        onReportItemClick = onReportItemClick
    )
}

@Composable
fun OwnerReportContent(
    modifier: Modifier = Modifier,
    uiState: OwnerUiState = OwnerUiState(),
    reportSummary: ReportPeriodSummaryUi = defaultReportPeriodSummary(),
    unreadNotificationCount: Int = 0,
    onEvent: (OwnerUiEvent) -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onSeeDetailClick: () -> Unit = {},
    onReportItemClick: (String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var showOutletFilterSheet by rememberSaveable { mutableStateOf(false) }
    var showSummaryRangePicker by rememberSaveable { mutableStateOf(false) }
    var showListRangePicker by rememberSaveable { mutableStateOf(false) }
    var showExportCsvSheet by rememberSaveable { mutableStateOf(false) }

    val filteredReports = remember(
        uiState.reportListItems,
        uiState.reportSearchQuery,
        uiState.reportOutletFilterId,
        uiState.reportDateFilter,
        uiState.reportSelectedDateMillis,
        uiState.listCustomStartMillis,
        uiState.listCustomEndMillis,
        uiState.reportReviewFilter
    ) {
        filterDailyReports(
            items = uiState.reportListItems,
            searchQuery = uiState.reportSearchQuery,
            outletFilterId = uiState.reportOutletFilterId,
            dateFilter = uiState.reportDateFilter,
            selectedDateMillis = uiState.reportSelectedDateMillis,
            reviewFilter = uiState.reportReviewFilter,
            customStartMillis = uiState.listCustomStartMillis,
            customEndMillis = uiState.listCustomEndMillis
        )
    }

    val reviewFilterChips = remember(uiState.reportListItems) {
        val needsReview = uiState.reportListItems.count { it.hasAlert }
        val rejected = uiState.reportListItems.count { it.reviewStatus == ReportReviewStatus.REJECTED }
        val approved = uiState.reportListItems.count { it.reviewStatus == ReportReviewStatus.APPROVED }
        listOf(
            ReportReviewFilter.ALL.name to ReportReviewFilter.ALL.label,
            ReportReviewFilter.NEEDS_REVIEW.name to if (needsReview > 0) "Perlu Ditinjau ($needsReview)" else "Perlu Ditinjau",
            ReportReviewFilter.REJECTED.name to if (rejected > 0) "Ditolak ($rejected)" else "Ditolak",
            ReportReviewFilter.APPROVED.name to if (approved > 0) "Disetujui ($approved)" else "Disetujui"
        )
    }

    val selectedOutletFilterName = remember(uiState.reportOutletFilterId, uiState.outlets) {
        uiState.reportOutletFilterId?.let { id ->
            uiState.outlets.firstOrNull { it.id == id }?.let { outlet ->
                if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SBPageHeader(
            eyebrow = "Owner",
            title = if (uiState.reportTabMode == ReportTabMode.SUMMARY) "Laporan" else "Daftar laporan",
            unreadNotificationCount = unreadNotificationCount,
            onNotificationClick = onNotificationClick,
            trailingAction = {
                SBCsvExportIconButton(
                    onClick = { showExportCsvSheet = true },
                    contentDescription = "Export laporan ke CSV"
                )
            }
        )

        SBSegmentedTabs(
            options = ReportTabMode.entries,
            selected = uiState.reportTabMode,
            labelOf = { it.label },
            onSelected = { onEvent(OwnerUiEvent.ReportTabSelected(it)) }
        )

        if (uiState.reportTabMode == ReportTabMode.SUMMARY) {
            var selectedBarIndex by rememberSaveable(reportSummary.periodLabel, reportSummary.dateRangeText, reportSummary.trendBars.size) {
                mutableStateOf<Int?>(null)
            }

            SBReportPeriodFilterBar(
                selectedPeriod = uiState.selectedReportPeriod,
                customStartMillis = uiState.reportCustomStartMillis,
                customEndMillis = uiState.reportCustomEndMillis,
                onSelectPreset = { onEvent(OwnerUiEvent.ReportPeriodSelected(it)) },
                onOpenCustomPicker = { showSummaryRangePicker = true },
                onClearCustomRange = { onEvent(OwnerUiEvent.ReportCustomRangeSelected(null, null)) }
            )

            // Total Omzet Hero
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total omzet (${reportSummary.periodLabel})",
                        color = SBColor.Grey_600,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    SBStatusBadge(
                        text = "${reportSummary.reportCount} laporan",
                        containerColor = SBColor.Grey_100,
                        contentColor = SBColor.Grey_600
                    )
                }
                Text(
                    text = formatRupiah(reportSummary.totalRevenue),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SBColor.Grey_700
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val deltaColor = when (reportSummary.deltaTrend) {
                        1 -> SBColor.Success_600
                        -1 -> SBColor.Primary_550
                        else -> SBColor.Grey_500
                    }
                    if (reportSummary.deltaTrend == 1 || reportSummary.deltaTrend == -1) {
                        Icon(
                            painter = painterResource(id = R.drawable.arrow_up),
                            contentDescription = if (reportSummary.deltaTrend == 1) "Naik" else "Turun",
                            tint = deltaColor,
                            modifier = Modifier
                                .size(12.dp)
                                .rotate(if (reportSummary.deltaTrend == -1) 180f else 0f)
                        )
                    }
                    Text(
                        text = reportSummary.deltaText,
                        color = deltaColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Tren Penjualan (Data Aktual)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Tren penjualan", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                            Text(reportSummary.dateRangeText, fontSize = 12.sp, color = SBColor.Grey_500)
                        }
                        Text(
                            text = reportSummary.maxBarRevenueText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_500
                        )
                    }

                    val hasAnyRevenue = reportSummary.trendBars.any { it.revenue > 0L }
                    if (!hasAnyRevenue) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Belum ada transaksi penjualan pada periode ini.",
                                fontSize = 13.sp,
                                color = SBColor.Grey_500
                            )
                        }
                    } else {
                        val activeIdx = selectedBarIndex?.takeIf { it in reportSummary.trendBars.indices }
                            ?: reportSummary.trendBars.indexOfLast { it.isHighlighted }.takeIf { it >= 0 }
                            ?: 0
                        val activeBar = reportSummary.trendBars[activeIdx]

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = SBColor.Grey_100.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeBar.detailLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = SBColor.Grey_600
                                )
                                Text(
                                    text = formatRupiah(activeBar.revenue),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Primary_550
                                )
                            }
                        }

                        val isScrollableChart = reportSummary.trendBars.size > 7
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                                .then(
                                    if (isScrollableChart) Modifier.horizontalScroll(rememberScrollState()) else Modifier
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            reportSummary.trendBars.forEachIndexed { idx, bar ->
                                val isSelected = idx == activeIdx
                                val barColor = if (isSelected) SBColor.Primary_550 else SBColor.Tertiary_100
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                    modifier = (if (isScrollableChart) Modifier.width(42.dp) else Modifier.weight(1f))
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { selectedBarIndex = idx }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(0.68f),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(bar.heightFraction)
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .background(barColor)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bar.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) SBColor.Primary_550 else SBColor.Grey_500,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Komposisi Pembayaran (Tunai vs QRIS)
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                val cashPct = (reportSummary.cashShareFraction * 100f).toInt()
                val qrisPct = if (reportSummary.totalRevenue > 0L) (100 - cashPct) else 0
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Komposisi pembayaran",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(if (reportSummary.totalRevenue > 0L) SBColor.Secondary_200 else SBColor.Grey_100)
                    ) {
                        if (reportSummary.cashShareFraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(reportSummary.cashShareFraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(SBColor.Primary_550)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Tunai ($cashPct%)", fontSize = 12.sp, color = SBColor.Grey_500)
                            Text(reportSummary.cashSalesText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("QRIS ($qrisPct%)", fontSize = 12.sp, color = SBColor.Grey_500)
                            Text(reportSummary.qrisSalesText, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                        }
                    }
                }
            }

            // Ringkasan Bisnis
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ringkasan bisnis", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                    TextButton(
                        onClick = onSeeDetailClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("Lihat detail", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                    }
                }

                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Column {
                        BusinessSummaryItem(
                            iconRes = R.drawable.ic_store,
                            title = "Total penjualan",
                            subtitle = "${reportSummary.totalProductsSoldText} • ${reportSummary.contributingOutletsCount} outlet",
                            value = reportSummary.totalSalesValueText,
                            valueColor = SBColor.Grey_700
                        )
                        HorizontalDivider(color = SBColor.Grey_100, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        BusinessSummaryItem(
                            iconRes = R.drawable.ic_wallet,
                            title = "Biaya operasional",
                            subtitle = reportSummary.operationalCostPercentText,
                            value = reportSummary.operationalCostValueText,
                            valueColor = SBColor.Grey_700
                        )
                        HorizontalDivider(color = SBColor.Grey_100, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        BusinessSummaryItem(
                            iconRes = R.drawable.ic_warning,
                            title = "Kerugian bahan rusak",
                            subtitle = if (reportSummary.damagedTotalUnits > 0) {
                                "${formatDecimal(reportSummary.damagedTotalUnits)} unit bahan rusak"
                            } else {
                                "Tidak ada bahan rusak"
                            },
                            value = reportSummary.damagedLossValueText,
                            valueColor = if (reportSummary.damagedEstimatedLoss > 0L) SBColor.Primary_550 else SBColor.Grey_600
                        )
                        HorizontalDivider(color = SBColor.Grey_100, thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        BusinessSummaryItem(
                            iconRes = R.drawable.ic_bar_chart,
                            title = "Pendapatan bersih",
                            subtitle = "Omzet dikurangi biaya operasional",
                            value = reportSummary.estimatedProfitValueText,
                            valueColor = SBColor.Success_600
                        )
                    }
                }
            }
        } else {
            val hasCustomDateRange = uiState.listCustomStartMillis != null
            val hasSelectedDate = uiState.reportSelectedDateMillis != null || hasCustomDateRange
            val hasSelectedOutlet = uiState.reportOutletFilterId != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SBSearchBar(
                    query = uiState.reportSearchQuery,
                    onQueryChange = { onEvent(OwnerUiEvent.ReportSearchChanged(it)) },
                    placeholder = "Cari outlet...",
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
                            contentDescription = "Filter outlet laporan",
                            tint = if (hasSelectedOutlet) SBColor.Primary_550 else SBColor.Grey_600,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = { showListRangePicker = true },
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
                            contentDescription = "Pilih rentang tanggal laporan",
                            tint = if (hasSelectedDate) SBColor.Primary_550 else SBColor.Grey_600,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (selectedOutletFilterName != null || hasSelectedDate) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedOutletFilterName != null) {
                        FilterChip(
                            selected = true,
                            onClick = { onEvent(OwnerUiEvent.ReportOutletFilterSelected(null)) },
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
                    uiState.listCustomStartMillis?.let { startMs ->
                        val (rangeLabel, daysCount) = remember(startMs, uiState.listCustomEndMillis) {
                            formatCustomDateRangeSummary(startMs, uiState.listCustomEndMillis)
                        }
                        val chipText = if (daysCount == 1L) "Tanggal: $rangeLabel  ✕" else "$rangeLabel  ✕"
                        FilterChip(
                            selected = true,
                            onClick = { onEvent(OwnerUiEvent.ReportListCustomRangeSelected(null, null)) },
                            label = {
                                Text(
                                    text = chipText,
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
                    } ?: uiState.reportSelectedDateMillis?.let { selectedMillis ->
                        val selectedDateLabel = remember(selectedMillis) { formatUtcDateMillis(selectedMillis) }
                        FilterChip(
                            selected = true,
                            onClick = { onEvent(OwnerUiEvent.ReportSpecificDateSelected(null)) },
                            label = {
                                Text(
                                    text = "Tanggal: $selectedDateLabel  ✕",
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

            SBFilterChipRow(
                options = reviewFilterChips,
                selectedKey = uiState.reportReviewFilter.name,
                onSelected = { key ->
                    val filter = ReportReviewFilter.entries.firstOrNull { it.name == key } ?: ReportReviewFilter.ALL
                    onEvent(OwnerUiEvent.ReportReviewFilterSelected(filter))
                }
            )

            val listDateOptions = remember {
                listOf("Semua", "Hari ini", "7 Hari", "30 Hari", "3 Bulan", "6 Bulan", "1 Tahun", REPORT_PERIOD_CUSTOM)
                    .map { it to it }
            }
            SBFilterChipRow(
                options = listDateOptions,
                selectedKey = when {
                    hasCustomDateRange -> REPORT_PERIOD_CUSTOM
                    uiState.reportSelectedDateMillis != null -> ""
                    else -> uiState.reportDateFilter
                },
                onSelected = { chosen ->
                    if (chosen == REPORT_PERIOD_CUSTOM) {
                        showListRangePicker = true
                    } else {
                        onEvent(OwnerUiEvent.ReportDateFilterSelected(chosen))
                    }
                }
            )

            Text(
                text = "${filteredReports.size} laporan ditemukan",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )

            if (filteredReports.isEmpty()) {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Tidak ada laporan yang cocok dengan filter saat ini.", fontSize = 14.sp, color = SBColor.Grey_500)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filteredReports.forEach { item ->
                        DailyReportListCard(item = item, onClick = { onReportItemClick(item.id) })
                    }
                }
            }
        }
    }

    if (showOutletFilterSheet) {
        SBOutletFilterBottomSheet(
            title = "Filter berdasarkan outlet",
            subtitle = "Cari nama atau alamat outlet untuk menyaring daftar laporan.",
            outlets = uiState.outlets,
            selectedOutletId = uiState.reportOutletFilterId,
            showAllOption = true,
            onDismiss = { showOutletFilterSheet = false },
            onSelectOutlet = { chosenId ->
                onEvent(OwnerUiEvent.ReportOutletFilterSelected(chosenId))
                showOutletFilterSheet = false
            }
        )
    }

    if (showSummaryRangePicker) {
        SBDateRangePickerSheet(
            initialStartMillis = uiState.reportCustomStartMillis,
            initialEndMillis = uiState.reportCustomEndMillis,
            onDismiss = { showSummaryRangePicker = false },
            onConfirm = { startMs, endMs ->
                onEvent(OwnerUiEvent.ReportCustomRangeSelected(startMs, endMs))
                showSummaryRangePicker = false
            },
            onReset = {
                onEvent(OwnerUiEvent.ReportCustomRangeSelected(null, null))
                showSummaryRangePicker = false
            }
        )
    }

    if (showListRangePicker) {
        SBDateRangePickerSheet(
            initialStartMillis = uiState.listCustomStartMillis ?: uiState.reportSelectedDateMillis,
            initialEndMillis = uiState.listCustomEndMillis ?: uiState.reportSelectedDateMillis,
            onDismiss = { showListRangePicker = false },
            onConfirm = { startMs, endMs ->
                onEvent(OwnerUiEvent.ReportListCustomRangeSelected(startMs, endMs))
                showListRangePicker = false
            },
            onReset = {
                onEvent(OwnerUiEvent.ReportListCustomRangeSelected(null, null))
                showListRangePicker = false
            },
            title = "Filter Tanggal Laporan"
        )
    }

    if (showExportCsvSheet) {
        val exportDataset = remember(
            uiState.reports,
            uiState.reportProducts,
            uiState.expenses,
            uiState.damagedMaterials,
            uiState.outlets,
            uiState.products,
            uiState.materials,
            uiState.users
        ) {
            CsvExportDataset(
                reports = uiState.reports,
                reportProducts = uiState.reportProducts,
                expenses = uiState.expenses,
                damagedMaterials = uiState.damagedMaterials,
                outlets = uiState.outlets,
                products = uiState.products,
                materials = uiState.materials,
                users = uiState.users
            )
        }
        ReportCsvExportSheet(
            dataset = exportDataset,
            isOwner = true,
            exportedByName = uiState.ownerName,
            initialOutletId = uiState.reportOutletFilterId,
            initialPeriodPreset = mapOwnerPeriodLabelToCsvPreset(uiState.selectedReportPeriod),
            initialCustomStartMillis = uiState.reportCustomStartMillis,
            initialCustomEndMillis = uiState.reportCustomEndMillis,
            initialReviewFilter = uiState.reportReviewFilter,
            onDismiss = { showExportCsvSheet = false }
        )
    }
}
