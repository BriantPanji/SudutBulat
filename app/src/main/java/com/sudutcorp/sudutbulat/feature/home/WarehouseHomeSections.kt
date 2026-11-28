package com.sudutcorp.sudutbulat.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.DistributionStatusBadge
import com.sudutcorp.sudutbulat.core.components.SBActionBanner
import com.sudutcorp.sudutbulat.core.components.SBMetricCard
import com.sudutcorp.sudutbulat.core.components.SBQuickActionTile
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.feature.distribution.DistributionCardRow
import com.sudutcorp.sudutbulat.feature.distribution.DistributionCardUi
import com.sudutcorp.sudutbulat.feature.distribution.WarehouseDashboardMetrics

@Composable
internal fun WarehouseHeroProgressCard(
    completedCount: Int,
    totalActiveOutlets: Int,
    pendingOutletsCount: Int,
    metrics: WarehouseDashboardMetrics,
    modifier: Modifier = Modifier
) {
    val progress = if (totalActiveOutlets > 0) {
        (completedCount.toFloat() / totalActiveOutlets.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val allDone = totalActiveOutlets > 0 && pendingOutletsCount == 0

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SBColor.Primary
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Distribusi rutin pagi hari ini",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$completedCount / $totalActiveOutlets",
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "outlet",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SBColor.Primary_500),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${metrics.completionPercent}%",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )

            HorizontalDivider(
                thickness = 1.dp,
                color = Color.White.copy(alpha = 0.22f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (allDone) {
                        "Semua outlet aktif sudah dikirim"
                    } else if (totalActiveOutlets == 0) {
                        "Belum ada outlet aktif"
                    } else {
                        "$pendingOutletsCount outlet belum dikirim"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = "${formatDecimal(metrics.todayTotalItemsSent)} item terkirim",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
internal fun WarehouseKpiGrid(
    metrics: WarehouseDashboardMetrics,
    pendingRequestsCount: Int,
    activeMaterialsCount: Int,
    totalActiveOutlets: Int,
    onInTransitClick: () -> Unit,
    onPendingRequestsClick: () -> Unit,
    onConfirmedClick: () -> Unit,
    onCatalogClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_truck,
                iconBgColor = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                title = "Dalam pengiriman",
                value = metrics.todayInTransitCount.toString(),
                subtitle = "menunggu konfirmasi",
                onClick = onInTransitClick
            )
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_bell,
                iconBgColor = SBColor.Warning_100,
                iconTint = SBColor.Warning_600,
                title = "Permintaan stok",
                value = pendingRequestsCount.toString(),
                subtitle = "menunggu persetujuan",
                onClick = onPendingRequestsClick
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_check,
                iconBgColor = SBColor.Success_100,
                iconTint = SBColor.Success_600,
                title = "Terkonfirmasi",
                value = metrics.todayConfirmedCount.toString(),
                subtitle = "diterima hari ini",
                onClick = onConfirmedClick
            )
            SBMetricCard(
                modifier = Modifier.weight(1f),
                iconRes = R.drawable.ic_box,
                iconBgColor = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                title = "Katalog & preset",
                value = "$activeMaterialsCount bahan",
                subtitle = "${metrics.outletsWithPresetCount}/$totalActiveOutlets preset siap",
                onClick = onCatalogClick
            )
        }
    }
}


@Composable
internal fun WarehouseIssueBanner(
    issueCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SBActionBanner(
        iconRes = R.drawable.ic_warning,
        title = "$issueCount pengiriman perlu ditinjau",
        subtitle = "Ada stok diterima sebagian atau tidak diterima outlet",
        onClick = onClick,
        iconBgColor = null,
        titleColor = SBColor.Grey_700,
        subtitleColor = SBColor.Grey_500,
        modifier = modifier
    )
}

@Composable
internal fun WarehouseQuickActionsRow(
    onCreateDistribution: () -> Unit,
    onManagePresets: () -> Unit,
    onOpenCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Aksi cepat",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = SBColor.Grey_700
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SBQuickActionTile(
                iconRes = R.drawable.ic_truck,
                iconBg = SBColor.Primary_100,
                iconTint = SBColor.Primary_550,
                label = "Kirim stok",
                onClick = onCreateDistribution,
                modifier = Modifier.weight(1f)
            )
            SBQuickActionTile(
                iconRes = R.drawable.ic_settings,
                iconBg = SBColor.Secondary_100,
                iconTint = SBColor.Secondary_500,
                label = "Atur preset",
                onClick = onManagePresets,
                modifier = Modifier.weight(1f)
            )
            SBQuickActionTile(
                iconRes = R.drawable.ic_box,
                iconBg = SBColor.Grey_100,
                iconTint = SBColor.Grey_600,
                label = "Katalog",
                onClick = onOpenCatalog,
                modifier = Modifier.weight(1f)
            )
        }
    }
}


@Composable
internal fun WarehousePendingRequestsSection(
    pendingRequests: List<DistributionCardUi>,
    isActionLoading: Boolean,
    onSeeAllClick: () -> Unit,
    onCardClick: (String) -> Unit,
    onApprove: (String) -> Unit,
    onRejectClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleRequests = remember(pendingRequests) { pendingRequests.take(MAX_DASHBOARD_REQUESTS) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Permintaan tambahan stok",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700
                )
                if (pendingRequests.isNotEmpty()) {
                    SBStatusBadge(
                        text = pendingRequests.size.toString(),
                        containerColor = SBColor.Warning_100,
                        contentColor = SBColor.Warning_600
                    )
                }
            }
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = if (pendingRequests.size > MAX_DASHBOARD_REQUESTS) {
                        "Lihat semua (${pendingRequests.size})"
                    } else {
                        "Semua"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550
                )
            }
        }

        if (visibleRequests.isEmpty()) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada permintaan tambahan stok yang menunggu.",
                        fontSize = 13.sp,
                        color = SBColor.Grey_500
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                visibleRequests.forEach { req ->
                    DistributionCardRow(
                        card = req,
                        isActionLoading = isActionLoading,
                        onClick = { onCardClick(req.id) },
                        onApprove = { onApprove(req.id) },
                        onReject = { onRejectClick(req.id) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun WarehousePendingOutletsSection(
    outlets: List<Outlet>,
    activeMaterialIds: Set<String>,
    onSeeAllClick: () -> Unit,
    onSendOutletClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleOutlets = remember(outlets) { outlets.take(MAX_DASHBOARD_PENDING_OUTLETS) }
    val hiddenCount = (outlets.size - visibleOutlets.size).coerceAtLeast(0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Belum dikirim hari ini",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )
            TextButton(
                onClick = onSeeAllClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Lihat semua",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550
                )
            }
        }

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SBColor.Grey_100)
        ) {
            Column {
                visibleOutlets.forEachIndexed { idx, outlet ->
                    val hasPreset = outlet.routinePreset.any {
                        it.quantity > 0 && it.materialId in activeMaterialIds
                    }
                    PendingOutletDashboardRow(
                        outlet = outlet,
                        hasPreset = hasPreset,
                        onClick = { onSendOutletClick(outlet.id) }
                    )
                    if (idx < visibleOutlets.lastIndex || hiddenCount > 0) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    }
                }
                if (hiddenCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSeeAllClick)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "+$hiddenCount outlet lainnya belum dikirim",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingOutletDashboardRow(
    outlet: Outlet,
    hasPreset: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayName = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
        outlet.name
    } else {
        "Outlet ${outlet.name}"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(10.dp),
            color = SBColor.Primary_100
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_store),
                    contentDescription = null,
                    tint = SBColor.Primary_550,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = displayName,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = SBColor.Grey_700,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (outlet.isOpen) SBColor.Success_500 else SBColor.Grey_300)
                )
                Text(
                    text = buildString {
                        append(if (outlet.isOpen) "Buka" else "Tutup")
                        append(" • ")
                        append(if (hasPreset) "Preset siap" else "Manual")
                    },
                    fontSize = 12.sp,
                    color = SBColor.Grey_500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SBStatusBadge(
                text = "Kirim",
                containerColor = SBColor.Primary_100,
                contentColor = SBColor.Primary_550
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = SBColor.Grey_400
            )
        }
    }
}

@Composable
internal fun WarehouseRecentActivitySection(
    recentCards: List<DistributionCardUi>,
    onHistoryClick: () -> Unit,
    onCardClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleCards = remember(recentCards) { recentCards.take(MAX_DASHBOARD_RECENT_ACTIVITY) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Aktivitas hari ini",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )
            TextButton(
                onClick = onHistoryClick,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text(
                    text = "Riwayat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Primary_550
                )
            }
        }

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SBColor.Grey_100)
        ) {
            if (visibleCards.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada distribusi yang dikirim hari ini.",
                        fontSize = 13.sp,
                        color = SBColor.Grey_500
                    )
                }
            } else {
                Column {
                    visibleCards.forEachIndexed { idx, card ->
                        RecentActivityRow(
                            card = card,
                            onClick = { onCardClick(card.id) }
                        )
                        if (idx < visibleCards.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentActivityRow(
    card: DistributionCardUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = card.outletName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "• ${card.type.label}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = SBColor.Grey_500
                )
            }
            Text(
                text = card.itemsSummary,
                fontSize = 12.sp,
                color = SBColor.Grey_500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DistributionStatusBadge(status = card.status)
            Text(
                text = card.todayTimeLabel,
                fontSize = 11.sp,
                color = SBColor.Grey_400
            )
        }
    }
}
