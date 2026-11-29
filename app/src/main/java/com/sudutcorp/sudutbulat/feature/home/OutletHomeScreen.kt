package com.sudutcorp.sudutbulat.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.sudutcorp.sudutbulat.core.components.SBConfirmDialog
import com.sudutcorp.sudutbulat.core.components.SBMetricCard
import com.sudutcorp.sudutbulat.core.components.SBPageHeader
import com.sudutcorp.sudutbulat.core.components.SBPhotoPreviewDialog
import com.sudutcorp.sudutbulat.core.components.SBSectionCard
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.feature.outlet.OutletPhotoOptionsBottomSheet
import com.sudutcorp.sudutbulat.feature.outlet.OutletStockFilter
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiEvent
import com.sudutcorp.sudutbulat.feature.outlet.OutletUiState
import com.sudutcorp.sudutbulat.feature.profile.rememberProfilePhotoLauncher
import java.text.SimpleDateFormat
import java.util.Locale

internal const val MAX_DASHBOARD_ITEMS = 3


@Composable
fun OutletHomeScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OutletUiState = OutletUiState(),
    onEvent: (OutletUiEvent) -> Unit = {},
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    onOpenStockTab: () -> Unit = {},
    onOpenReportTab: () -> Unit = {}
) {
    val outlet = uiState.assignedOutlet
    val metrics = uiState.dashboardMetrics
    var showToggleOpenDialog by rememberSaveable { mutableStateOf(false) }
    var showOutletPhotoSheet by rememberSaveable { mutableStateOf(false) }
    var showOutletPhotoPreview by rememberSaveable { mutableStateOf(false) }

    val outletPhotoLauncher = rememberProfilePhotoLauncher(
        onPhotoReady = { bytes -> onEvent(OutletUiEvent.UpdateAssignedOutletPhoto(bytes)) },
        onError = {},
        targetSizePx = ProfileImageProcessor.TARGET_CATALOG_PX,
        enableCrop = true
    )

    val firstName = remember(uiState.staffName) {
        uiState.staffName.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: "Staf"
    }
    val initials = buildInitials(uiState.staffName)
    val todayDistributions = remember(uiState.distributions) {
        uiState.distributions.filter { it.isToday }.take(MAX_DASHBOARD_ITEMS)
    }
    val recentReportsPreview = remember(uiState.recentReports) {
        uiState.recentReports.take(MAX_DASHBOARD_ITEMS)
    }
    val reportDateFmt = remember {
        SimpleDateFormat("EEE, dd MMM yyyy", Locale.forLanguageTag("id-ID"))
    }

    val openStockWithFilter: (OutletStockFilter) -> Unit = { filter ->
        onEvent(OutletUiEvent.SelectStockFilter(filter))
        onOpenStockTab()
    }
    val openStockRequest: () -> Unit = {
        onEvent(OutletUiEvent.SetStockRequestSheetVisible(true))
        onOpenStockTab()
    }
    val openDailyReportContextual: () -> Unit = {
        val today = uiState.todayReport
        if (today != null) {
            onEvent(OutletUiEvent.LoadExistingReportForEdit(today.id))
        } else {
            onEvent(OutletUiEvent.OpenCreateDailyReport())
        }
        onOpenReportTab()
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
                eyebrow = "Dashboard Outlet",
                title = "Halo, $firstName",
                unreadNotificationCount = unreadNotificationCount,
                onNotificationClick = onNotificationClick
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (metrics.todayDateLabel.isNotBlank()) {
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
                                text = metrics.todayDateLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SBColor.Grey_500
                            )
                        }
                    }
                }
                if (outlet != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SBColor.Secondary_100
                    ) {
                        Text(
                            text = "${outlet.openTime} – ${outlet.closeTime}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Secondary_500,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        AssignedOutletCard(
            outlet = outlet,
            isToggleEnabled = outlet != null && outlet.isActive && !uiState.isActionLoading,
            onToggleOpenClick = { showToggleOpenDialog = true },
            isUpdatingPhoto = uiState.isUpdatingOutletPhoto,
            onPhotoClick = { showOutletPhotoSheet = true }
        )

        OutletHeroSalesCard(
            metrics = metrics,
            onClick = openDailyReportContextual
        )

        if (uiState.arrivedDistributions.isNotEmpty()) {
            OutletArrivedDistributionBanner(
                arrivedDistributions = uiState.arrivedDistributions,
                onConfirmNowClick = { distId ->
                    onEvent(OutletUiEvent.OpenConfirmDistribution(distId))
                    onOpenStockTab()
                }
            )
        }

        if (uiState.rejectedReports.isNotEmpty()) {
            OutletRejectedReportsBanner(
                rejectedReports = uiState.rejectedReports,
                onFixReportClick = { reportId ->
                    onEvent(OutletUiEvent.LoadExistingReportForEdit(reportId))
                    onOpenReportTab()
                }
            )
        }

        val inTransitOnlyCount = (metrics.pendingConfirmCount - metrics.arrivedPendingCount).coerceAtLeast(0)
        if (inTransitOnlyCount > 0) {
            OutletPendingConfirmBanner(
                pendingCount = inTransitOnlyCount,
                onClick = { openStockWithFilter(OutletStockFilter.NEED_CONFIRM) }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val stockSub = if (metrics.pendingRequestCount > 0) {
                "${metrics.pendingRequestCount} request menunggu"
            } else {
                metrics.morningRoutineStatusLabel
            }
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_truck,
                iconBgColor = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                title = "Stok hari ini",
                value = "${formatDecimal(metrics.todayReceivedUnits)} unit",
                subtitle = stockSub,
                onClick = { openStockWithFilter(OutletStockFilter.ALL) }
            )
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_wallet,
                iconBgColor = if (metrics.hasTodayReport) SBColor.Success_100 else SBColor.Secondary_100,
                iconTint = if (metrics.hasTodayReport) SBColor.Success_600 else SBColor.Secondary_500,
                title = "Laporan closing",
                value = if (metrics.hasTodayReport) "Terkirim" else "Belum",
                subtitle = if (metrics.hasTodayReport) {
                    "Pukul ${metrics.todayReportTimeLabel ?: "-"}"
                } else {
                    "Tutup pkl ${outlet?.closeTime ?: "21.00"}"
                },
                onClick = openDailyReportContextual
            )
        }

        OutletQuickActionsRow(
            pendingConfirmCount = metrics.pendingConfirmCount,
            hasTodayReport = metrics.hasTodayReport,
            onCheckStockClick = {
                val target = if (metrics.pendingConfirmCount > 0) {
                    OutletStockFilter.NEED_CONFIRM
                } else {
                    OutletStockFilter.ALL
                }
                openStockWithFilter(target)
            },
            onRequestStockClick = openStockRequest,
            onReportClick = openDailyReportContextual
        )

        SBSectionCard(
            title = "Distribusi & request hari ini",
            actionText = "Lihat semua",
            onActionClick = { openStockWithFilter(OutletStockFilter.ALL) }
        ) {
            if (todayDistributions.isEmpty()) {
                Text(
                    text = "Belum ada pengiriman atau request stok hari ini.",
                    fontSize = 13.sp,
                    color = SBColor.Grey_500,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                todayDistributions.forEachIndexed { idx, dist ->
                    TodayDistributionCompactRow(
                        dist = dist,
                        onClick = {
                            val filter = when {
                                dist.status == com.sudutcorp.sudutbulat.data.model.DistributionStatus.SENT ||
                                    dist.status == com.sudutcorp.sudutbulat.data.model.DistributionStatus.ARRIVED ->
                                    OutletStockFilter.NEED_CONFIRM
                                dist.status == com.sudutcorp.sudutbulat.data.model.DistributionStatus.DRAFT ->
                                    OutletStockFilter.REQUEST
                                else -> OutletStockFilter.ALL
                            }
                            openStockWithFilter(filter)
                        }
                    )
                    if (idx < todayDistributions.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    }
                }
            }
        }

        SBSectionCard(
            title = "Riwayat laporan harian",
            actionText = if (metrics.hasTodayReport) "Edit hari ini" else "Input baru",
            onActionClick = openDailyReportContextual
        ) {
            if (recentReportsPreview.isEmpty()) {
                Text(
                    text = "Belum ada riwayat laporan harian di outlet ini.",
                    fontSize = 13.sp,
                    color = SBColor.Grey_500,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                recentReportsPreview.forEachIndexed { idx, report ->
                    val isTodayItem = uiState.todayReport?.id == report.id
                    RecentDailyReportRow(
                        report = report,
                        dateLabel = if (isTodayItem) "Hari ini" else reportDateFmt.format(report.date.toDate()),
                        onClick = {
                            onEvent(OutletUiEvent.LoadExistingReportForEdit(report.id))
                            onOpenReportTab()
                        }
                    )
                    if (idx < recentReportsPreview.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    }
                }
            }
        }
    }

    if (showToggleOpenDialog && outlet != null) {
        val nextOpen = !outlet.isOpen
        val displayName = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
            outlet.name
        } else {
            "Outlet ${outlet.name}"
        }
        SBConfirmDialog(
            title = if (nextOpen) "Buka operasional outlet?" else "Tutup operasional outlet?",
            description = if (nextOpen) {
                "$displayName akan ditandai sedang Buka untuk operasional hari ini."
            } else {
                "$displayName akan ditandai Tutup. Pastikan laporan harian sudah dikirim sebelum selesai bertugas."
            },
            confirmText = if (nextOpen) "Ya, Buka" else "Ya, Tutup",
            cancelText = "Batal",
            iconRes = R.drawable.ic_store,
            iconBgColor = if (nextOpen) SBColor.Success_100 else SBColor.Secondary_100,
            iconTint = if (nextOpen) SBColor.Success_600 else SBColor.Secondary_500,
            onDismiss = { showToggleOpenDialog = false },
            onConfirm = {
                showToggleOpenDialog = false
                onEvent(OutletUiEvent.ToggleAssignedOutletOpen)
            }
        )
    }

    if (showOutletPhotoSheet && outlet != null && outlet.isActive) {
        val hasPhoto = !outlet.photoUrl.isNullOrBlank()
        OutletPhotoOptionsBottomSheet(
            hasExistingPhoto = hasPhoto,
            onDismiss = { showOutletPhotoSheet = false },
            onPickFromGalleryClick = {
                showOutletPhotoSheet = false
                outletPhotoLauncher.launchGalleryPicker()
            },
            onTakePhotoClick = {
                showOutletPhotoSheet = false
                outletPhotoLauncher.launchCameraCapture()
            },
            onViewPhotoClick = if (hasPhoto) {
                {
                    showOutletPhotoSheet = false
                    showOutletPhotoPreview = true
                }
            } else {
                null
            },
            onRemovePhotoClick = {
                showOutletPhotoSheet = false
                onEvent(OutletUiEvent.RemoveAssignedOutletPhoto)
            }
        )
    }

    val previewPhotoUrl = outlet?.photoUrl?.takeIf { it.isNotBlank() }
    if (showOutletPhotoPreview && previewPhotoUrl != null) {
        SBPhotoPreviewDialog(
            photoUrl = previewPhotoUrl,
            contentDescription = outlet.name,
            onDismiss = { showOutletPhotoPreview = false }
        )
    }
}
