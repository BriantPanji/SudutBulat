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
import androidx.compose.runtime.remember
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
import com.sudutcorp.sudutbulat.feature.owner.OwnerUiState

internal const val MAX_DASHBOARD_OUTLETS = 4
internal const val MAX_DASHBOARD_REPORTS = 3


@Composable
fun HomeScreen(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    uiState: OwnerUiState = OwnerUiState(),
    unreadNotificationCount: Int = 0,
    onNotificationClick: () -> Unit = {},
    onSeeAllOutletsClick: () -> Unit = {},
    onOutletClick: (String) -> Unit = {},
    onReviewReportsClick: () -> Unit = {},
    onOpenReportsSummaryClick: () -> Unit = {},
    onOpenReportsListClick: () -> Unit = {},
    onReportClick: (String) -> Unit = {},
    onAddOutletClick: () -> Unit = {},
    onAddUserClick: () -> Unit = {},
    onOpenCatalogClick: () -> Unit = {}
) {
    val metrics = uiState.dashboardMetrics
    val firstName = remember(uiState.ownerName) {
        uiState.ownerName.trim().split(Regex("\\s+")).firstOrNull()?.takeIf { it.isNotBlank() } ?: "Owner"
    }
    val topOutlets = remember(uiState.outletItems) {
        uiState.outletItems.filter { it.isActive }.sortedBy { it.rank }.take(MAX_DASHBOARD_OUTLETS)
    }
    val recentReports = remember(uiState.reportListItems) {
        uiState.reportListItems.take(MAX_DASHBOARD_REPORTS)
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
        // 1. Header + Live Date & Outlet Status Chips
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SBPageHeader(
                eyebrow = "Ringkasan bisnis",
                title = "${metrics.greetingPrefix}, $firstName",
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
                val hasOpenOutlet = metrics.openOutletsCount > 0
                Surface(
                    onClick = onSeeAllOutletsClick,
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasOpenOutlet) SBColor.Success_100 else SBColor.Grey_100
                ) {
                    Text(
                        text = if (metrics.activeOutletsCount == 0) {
                            "0 outlet aktif"
                        } else {
                            "${metrics.openOutletsCount}/${metrics.activeOutletsCount} buka"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasOpenOutlet) SBColor.Success_600 else SBColor.Grey_600,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // 2. Hero Revenue Card (Omzet, Target Progress, Delta vs Kemarin, Cash/QRIS, Closing)
        OwnerHeroRevenueCard(
            metrics = metrics,
            onClick = onOpenReportsSummaryClick
        )

        // 3. Contextual Alert Banner (only shown when reports need review)
        if (metrics.reviewReportsCount > 0) {
            WarningLaporan(
                count = metrics.reviewReportsCount,
                onClick = onReviewReportsClick
            )
        }

        // 4. 2x2 KPI Grid (PRD 3.1: Produk Terjual, Pengeluaran, Bahan Rusak & Est. Rugi, Est. Bersih)
        OwnerKpiGrid(
            metrics = metrics,
            onSoldClick = onOpenReportsSummaryClick,
            onExpenseClick = onOpenReportsSummaryClick,
            onDamagedClick = onOpenReportsListClick,
            onNetClick = onOpenReportsSummaryClick
        )

        // 5. Quick Actions Row (PRD 3.1: Tambah Outlet, Tambah Akun, Katalog)
        OwnerQuickActionsRow(
            onAddOutletClick = onAddOutletClick,
            onAddUserClick = onAddUserClick,
            onOpenCatalogClick = onOpenCatalogClick
        )

        // 6. Warehouse Distribution Overview Today (live from material_distributions)
        OwnerDistributionSummaryCard(metrics = metrics)

        // 7. Outlet Performance Ranking
        OwnerOutletPerformanceSection(
            outlets = topOutlets,
            onSeeAllClick = onSeeAllOutletsClick,
            onOutletClick = onOutletClick
        )

        // 8. Recent Daily Reports
        OwnerRecentReportsSection(
            reports = recentReports,
            onSeeAllClick = onOpenReportsListClick,
            onReportClick = onReportClick
        )
    }
}
