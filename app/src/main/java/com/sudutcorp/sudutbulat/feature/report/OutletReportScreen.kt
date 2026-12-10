package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBDateRangePickerSheet
import com.sudutcorp.sudutbulat.core.components.SBFilterChipRow
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBSearchBar
import com.sudutcorp.sudutbulat.core.components.SBSegmentedTabs
import com.sudutcorp.sudutbulat.core.components.formatCustomDateRangeSummary
import com.sudutcorp.sudutbulat.core.export.CsvExportDataset
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.feature.outlet.OutletReportHistoryFilter
import com.sudutcorp.sudutbulat.feature.outlet.OutletReportTabMode
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEffect
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.outlet.ReportDateCandidateUi
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutletReportScreen(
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

    var historySearchQuery by rememberSaveable { mutableStateOf("") }
    var historyFilterName by rememberSaveable { mutableStateOf(OutletReportHistoryFilter.ALL.name) }
    var historyCustomStartMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var historyCustomEndMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var showHistoryRangePicker by rememberSaveable { mutableStateOf(false) }
    var detailReportId by rememberSaveable { mutableStateOf<String?>(null) }
    var showExportCsvSheet by rememberSaveable { mutableStateOf(false) }
    var exportSingleReportId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedHistoryFilter = remember(historyFilterName) {
        OutletReportHistoryFilter.entries.firstOrNull { it.name == historyFilterName }
            ?: OutletReportHistoryFilter.ALL
    }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            if (effect is OutletUiEffect.DailyReportSaved) {
                detailReportId = null
            }
        }
    }

    val eyebrow = uiState.assignedOutlet?.let { outlet ->
        if (outlet.name.startsWith("Outlet", ignoreCase = true)) outlet.name else "Outlet ${outlet.name}"
    } ?: "Staf Outlet"
    val initials = buildInitials(uiState.staffName)

    val missingCandidates = remember(uiState.reportDateCandidates) {
        uiState.reportDateCandidates.filter { !it.hasExistingReport }
    }
    val editableCount = remember(uiState.reportHistoryItems) {
        uiState.reportHistoryItems.count { it.isEditable }
    }

    val historyChipOptions = remember(uiState.reportHistoryItems.size, editableCount) {
        listOf(
            OutletReportHistoryFilter.ALL.name to "Semua (${uiState.reportHistoryItems.size})",
            OutletReportHistoryFilter.EDITABLE.name to "Bisa Diedit ($editableCount)",
            OutletReportHistoryFilter.DAYS_7.name to "7 Hari",
            OutletReportHistoryFilter.DAYS_30.name to "30 Hari",
            OutletReportHistoryFilter.MONTHS_3.name to "3 Bulan",
            OutletReportHistoryFilter.MONTHS_6.name to "6 Bulan",
            OutletReportHistoryFilter.YEAR_1.name to "1 Tahun",
            OutletReportHistoryFilter.CUSTOM.name to "Custom"
        )
    }

    val filteredHistoryItems = remember(
        uiState.reportHistoryItems,
        selectedHistoryFilter,
        historyCustomStartMillis,
        historyCustomEndMillis,
        historySearchQuery
    ) {
        val q = historySearchQuery.trim().lowercase(Locale.ROOT)
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val customRange: Pair<LocalDate, LocalDate>? = historyCustomStartMillis?.let { startMs ->
            val s = Instant.ofEpochMilli(startMs).atZone(ZoneOffset.UTC).toLocalDate()
            val e = Instant.ofEpochMilli(historyCustomEndMillis ?: startMs).atZone(ZoneOffset.UTC).toLocalDate()
            if (s.isAfter(e)) e to s else s to e
        }
        uiState.reportHistoryItems.filter { item ->
            val itemDate = Instant.ofEpochMilli(item.dateMillis).atZone(zoneId).toLocalDate()
            val matchesFilter = when (selectedHistoryFilter) {
                OutletReportHistoryFilter.ALL -> true
                OutletReportHistoryFilter.EDITABLE -> item.isEditable
                OutletReportHistoryFilter.DAYS_7 -> item.daysAgo in 0..6
                OutletReportHistoryFilter.DAYS_30 -> item.daysAgo in 0..29
                OutletReportHistoryFilter.MONTHS_3 -> item.daysAgo in 0..89
                OutletReportHistoryFilter.MONTHS_6 ->
                    !itemDate.isBefore(today.minusMonths(6L).plusDays(1L)) && !itemDate.isAfter(today)
                OutletReportHistoryFilter.YEAR_1 ->
                    !itemDate.isBefore(today.minusYears(1L).plusDays(1L)) && !itemDate.isAfter(today)
                OutletReportHistoryFilter.CUSTOM -> customRange?.let { (start, end) ->
                    !itemDate.isBefore(start) && !itemDate.isAfter(end)
                } ?: true
            }
            if (!matchesFilter) return@filter false
            if (q.isBlank()) return@filter true

            item.dateLabel.lowercase(Locale.ROOT).contains(q) ||
                item.fullDateLabel.lowercase(Locale.ROOT).contains(q) ||
                item.createdByName.lowercase(Locale.ROOT).contains(q) ||
                item.expenseLines.any { it.note?.lowercase(Locale.ROOT)?.contains(q) == true } ||
                item.damagedLines.any {
                    it.materialName.lowercase(Locale.ROOT).contains(q) ||
                        (it.note?.lowercase(Locale.ROOT)?.contains(q) == true)
                }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .pointerInput(Unit) { detectTapGestures(onTap = { focusManager.clearFocus() }) },
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "report_header", contentType = "header") {
            SBPageHeader(
                eyebrow = eyebrow,
                title = "Laporan Harian",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick,
                trailingAction = {
                    SBCsvExportIconButton(
                        onClick = {
                            exportSingleReportId = null
                            showExportCsvSheet = true
                        },
                        contentDescription = "Export laporan outlet ke CSV"
                    )
                }
            )
        }

        item(key = "report_status_cta_card", contentType = "status_cta") {
            ReportTopActionCard(
                todayReport = uiState.todayReport,
                missingCandidates = missingCandidates,
                isLoadingEdit = uiState.reportForm.isLoadingExisting,
                onCreateTodayOrMissingClick = { preferredTs ->
                    onEvent(OutletUiEvent.OpenCreateDailyReport(preferredTs))
                },
                onEditTodayClick = { reportId ->
                    onEvent(OutletUiEvent.LoadExistingReportForEdit(reportId))
                }
            )
        }

        item(key = "report_main_tabs", contentType = "main_tabs") {
            SBSegmentedTabs(
                options = OutletReportTabMode.entries,
                selected = uiState.reportTabMode,
                labelOf = { tab ->
                    if (tab == OutletReportTabMode.HISTORY && uiState.reportHistoryItems.isNotEmpty()) {
                        "${tab.label} (${uiState.reportHistoryItems.size})"
                    } else {
                        tab.label
                    }
                },
                onSelected = { onEvent(OutletUiEvent.SelectReportTab(it)) }
            )
        }

        if (uiState.reportTabMode == OutletReportTabMode.SUMMARY) {
            item(key = "report_summary_content", contentType = "summary_content") {
                OutletReportSummaryTabContent(
                    selectedPeriod = uiState.selectedReportPeriod,
                    customStartMillis = uiState.customReportStartMillis,
                    customEndMillis = uiState.customReportEndMillis,
                    summary = uiState.reportPeriodSummary,
                    onSelectPeriod = { onEvent(OutletUiEvent.SelectReportSummaryPeriod(it)) },
                    onSelectCustomRange = { startMs, endMs ->
                        onEvent(OutletUiEvent.SelectReportSummaryCustomRange(startMs, endMs))
                    },
                    onSeeHistoryClick = {
                        onEvent(OutletUiEvent.SelectReportTab(OutletReportTabMode.HISTORY))
                    }
                )
            }
        } else {
            item(key = "report_history_search", contentType = "history_search") {
                SBSearchBar(
                    query = historySearchQuery,
                    onQueryChange = { historySearchQuery = it },
                    placeholder = "Cari tanggal, staf pengirim, atau catatan..."
                )
            }

            item(key = "report_history_filters", contentType = "history_filters") {
                SBFilterChipRow(
                    options = historyChipOptions,
                    selectedKey = selectedHistoryFilter.name,
                    onSelected = { key ->
                        if (key == OutletReportHistoryFilter.CUSTOM.name) {
                            showHistoryRangePicker = true
                        } else {
                            historyFilterName = key
                            historyCustomStartMillis = null
                            historyCustomEndMillis = null
                        }
                    }
                )
            }

            if (selectedHistoryFilter == OutletReportHistoryFilter.CUSTOM && historyCustomStartMillis != null) {
                item(key = "report_history_custom_banner", contentType = "history_custom_banner") {
                    val startMs = historyCustomStartMillis!!
                    val (rangeLabel, daysCount) = remember(startMs, historyCustomEndMillis) {
                        formatCustomDateRangeSummary(startMs, historyCustomEndMillis)
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showHistoryRangePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        color = SBColor.Primary_100.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, SBColor.Primary_200)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.calendar),
                                    contentDescription = null,
                                    tint = SBColor.Primary_550,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$rangeLabel ($daysCount hari)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SBColor.Primary_600
                                )
                            }
                            Text(
                                text = "Ubah",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                }
            }

            item(key = "report_history_toolbar", contentType = "history_toolbar") {
                val hasActiveFilter = selectedHistoryFilter != OutletReportHistoryFilter.ALL ||
                    historySearchQuery.isNotBlank()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredHistoryItems.size} laporan ditemukan",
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
                                    historyFilterName = OutletReportHistoryFilter.ALL.name
                                    historyCustomStartMillis = null
                                    historyCustomEndMillis = null
                                    historySearchQuery = ""
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    } else {
                        Text(
                            text = "Edit maks. 3 hari terakhir",
                            fontSize = 12.sp,
                            color = SBColor.Grey_500
                        )
                    }
                }
            }

            if (filteredHistoryItems.isEmpty()) {
                item(key = "report_history_empty", contentType = "history_empty") {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, SBColor.Grey_100)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                color = SBColor.Grey_100
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_bar_chart),
                                        contentDescription = null,
                                        tint = SBColor.Grey_500,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Belum ada laporan untuk filter ini",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_700
                            )
                            Text(
                                text = "Coba ubah kata kunci pencarian atau buat laporan harian baru.",
                                fontSize = 13.sp,
                                color = SBColor.Grey_500,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = filteredHistoryItems,
                    key = { it.id },
                    contentType = { "outlet_report_history_card" }
                ) { item ->
                    OutletReportHistoryCard(
                        item = item,
                        isLoadingEdit = uiState.reportForm.isLoadingExisting,
                        onClick = { detailReportId = item.id },
                        onEditClick = { onEvent(OutletUiEvent.LoadExistingReportForEdit(item.id)) }
                    )
                }
            }
        }
    }

    val detailItem = detailReportId?.let { id ->
        uiState.reportHistoryItems.firstOrNull { it.id == id }
    }
    if (detailItem != null) {
        OutletReportDetailBottomSheet(
            item = detailItem,
            outletName = eyebrow.substringBefore(" •"),
            isLoadingEdit = uiState.reportForm.isLoadingExisting,
            onDismiss = { detailReportId = null },
            onEditClick = {
                detailReportId = null
                onEvent(OutletUiEvent.LoadExistingReportForEdit(detailItem.id))
            },
            onExportCsvClick = {
                detailReportId = null
                exportSingleReportId = detailItem.id
                showExportCsvSheet = true
            }
        )
    }

    if (showExportCsvSheet) {
        val exportDataset = remember(
            uiState.rawReports,
            uiState.rawReportProducts,
            uiState.rawReportExpenses,
            uiState.rawReportDamaged,
            uiState.rawOutlets,
            uiState.rawProducts,
            uiState.rawMaterials,
            uiState.rawUsers
        ) {
            CsvExportDataset(
                reports = uiState.rawReports,
                reportProducts = uiState.rawReportProducts,
                expenses = uiState.rawReportExpenses,
                damagedMaterials = uiState.rawReportDamaged,
                outlets = uiState.rawOutlets,
                products = uiState.rawProducts,
                materials = uiState.rawMaterials,
                users = uiState.rawUsers
            )
        }
        ReportCsvExportSheet(
            dataset = exportDataset,
            isOwner = false,
            exportedByName = uiState.staffName,
            initialOutletId = uiState.assignedOutlet?.id,
            initialPeriodPreset = mapOwnerPeriodLabelToCsvPreset(uiState.selectedReportPeriod),
            initialCustomStartMillis = uiState.customReportStartMillis,
            initialCustomEndMillis = uiState.customReportEndMillis,
            singleReportId = exportSingleReportId,
            lockedOutletName = eyebrow.substringBefore(" •"),
            onDismiss = {
                showExportCsvSheet = false
                exportSingleReportId = null
            }
        )
    }

    if (showHistoryRangePicker) {
        SBDateRangePickerSheet(
            initialStartMillis = historyCustomStartMillis,
            initialEndMillis = historyCustomEndMillis,
            onDismiss = { showHistoryRangePicker = false },
            onConfirm = { startMs, endMs ->
                historyCustomStartMillis = startMs
                historyCustomEndMillis = endMs
                historyFilterName = OutletReportHistoryFilter.CUSTOM.name
                showHistoryRangePicker = false
            },
            onReset = {
                historyCustomStartMillis = null
                historyCustomEndMillis = null
                historyFilterName = OutletReportHistoryFilter.ALL.name
                showHistoryRangePicker = false
            },
            title = "Filter Riwayat Laporan"
        )
    }

    val isFormOpen = uiState.reportForm.isFormVisible || !uiState.reportForm.editingReportId.isNullOrBlank()
    if (isFormOpen) {
        OutletReportFormDialog(
            outletName = eyebrow.substringBefore(" •"),
            form = uiState.reportForm,
            dateCandidates = uiState.reportDateCandidates,
            activeProducts = uiState.activeProducts,
            activeMaterials = uiState.activeMaterials,
            onEvent = onEvent
        )
    }

    val duplicateReport = uiState.reportForm.pendingDuplicateReport
    if (duplicateReport != null) {
        val dayOnlyFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")) }
        val dupDateLabel = dayOnlyFmt.format(Date(duplicateReport.date.toDate().time))
        AlertDialog(
            onDismissRequest = { onEvent(OutletUiEvent.DismissDuplicateReportAlert) },
            containerColor = Color.White,
            title = { Text("Laporan sudah ada", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Laporan harian untuk tanggal $dupDateLabel sudah tercatat (${formatRupiah(duplicateReport.totalRevenue)}, ${duplicateReport.totalSold} pcs).",
                        fontSize = 13.sp,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "Sistem menolak pembuatan laporan ganda di tanggal yang sama. Apakah Anda ingin memperbarui laporan tersebut?",
                        fontSize = 13.sp,
                        color = SBColor.Grey_600
                    )
                    TextButton(
                        onClick = { onEvent(OutletUiEvent.LoadExistingReportForEdit(duplicateReport.id)) }
                    ) {
                        Text(
                            text = "Muat data lama ke form untuk diedit",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Primary_550
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onEvent(OutletUiEvent.ConfirmOverwriteDuplicateReport(duplicateReport.id)) }
                ) {
                    Text("Ya, Perbarui", fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(OutletUiEvent.DismissDuplicateReportAlert) }) {
                    Text("Batal", color = SBColor.Grey_600)
                }
            }
        )
    }
}

@Composable
private fun ReportTopActionCard(
    todayReport: com.sudutcorp.sudutbulat.data.model.DailyReport?,
    missingCandidates: List<ReportDateCandidateUi>,
    isLoadingEdit: Boolean,
    onCreateTodayOrMissingClick: (com.google.firebase.Timestamp?) -> Unit,
    onEditTodayClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("HH.mm", Locale.forLanguageTag("id-ID")) }
    val missingPastDays = remember(missingCandidates) {
        missingCandidates.filter { it.daysAgo > 0 }
    }

    if (todayReport == null) {
        OutlinedCard(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = SBColor.Primary_100.copy(alpha = 0.5f)
            ),
            border = BorderStroke(1.dp, SBColor.Primary_200)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_wallet),
                                contentDescription = null,
                                tint = SBColor.Primary_550,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Laporan hari ini belum dikirim",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = if (missingPastDays.isNotEmpty()) {
                                "Ada ${missingPastDays.size} hari sebelumnya (≤7 hari) yang juga belum dilaporkan."
                            } else {
                                "Catat penjualan produk, pengeluaran, dan bahan rusak saat tutup toko."
                            },
                            fontSize = 12.sp,
                            color = SBColor.Grey_600
                        )
                    }
                }

                Button(
                    onClick = { onCreateTodayOrMissingClick(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Primary_550,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Buat laporan hari ini",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    } else {
        val isTodayRejected = todayReport.reviewStatus == ReportReviewStatus.REJECTED
        val cardBg = if (isTodayRejected) {
            SBColor.Error_100.copy(alpha = 0.65f)
        } else {
            SBColor.Success_100.copy(alpha = 0.65f)
        }
        val cardBorder = if (isTodayRejected) SBColor.Primary_200 else SBColor.Success_300
        val accentColor = if (isTodayRejected) SBColor.Primary_550 else SBColor.Success_600

        OutlinedCard(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(
                containerColor = cardBg
            ),
            border = BorderStroke(1.dp, cardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painter = painterResource(
                                        if (isTodayRejected) R.drawable.ic_warning else R.drawable.ic_check
                                    ),
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when (todayReport.reviewStatus) {
                                    ReportReviewStatus.REJECTED -> "Laporan hari ini ditolak Owner"
                                    ReportReviewStatus.APPROVED -> "Laporan hari ini disetujui Owner"
                                    ReportReviewStatus.PENDING -> "Laporan hari ini sudah terkirim"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                            Text(
                                text = "${formatRupiah(todayReport.totalRevenue)} • ${todayReport.totalSold} pcs (${timeFmt.format(todayReport.date.toDate())})",
                                fontSize = 12.sp,
                                color = SBColor.Grey_700
                            )
                        }
                    }

                    Surface(
                        onClick = { if (!isLoadingEdit) onEditTodayClick(todayReport.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, cardBorder)
                    ) {
                        Text(
                            text = when {
                                isLoadingEdit -> "Memuat..."
                                isTodayRejected -> "Perbaiki"
                                else -> "Edit"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                if (isTodayRejected && !todayReport.reviewNote.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = "Catatan Owner: \"${todayReport.reviewNote}\"",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Primary_550,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (missingPastDays.isNotEmpty()) {
                    HorizontalDivider(thickness = 1.dp, color = SBColor.Success_300.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${missingPastDays.size} hari sebelumnya belum memiliki laporan",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Grey_700,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = "Isi laporan susulan →",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCreateTodayOrMissingClick(missingPastDays.first().timestamp) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
