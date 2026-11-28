package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.feature.owner.DailyReportListItemUi
import com.sudutcorp.sudutbulat.feature.owner.ReportPeriodSummaryUi

@Composable
internal fun DailyReportListCard(
    item: DailyReportListItemUi,
    onClick: () -> Unit
) {
    val isRejected = item.reviewStatus == ReportReviewStatus.REJECTED
    val isApproved = item.reviewStatus == ReportReviewStatus.APPROVED
    val borderColor = when {
        isRejected -> SBColor.Primary_200
        item.hasAlert -> SBColor.Secondary_200
        else -> SBColor.Grey_100
    }
    val iconBg = when {
        isRejected -> SBColor.Error_100
        item.hasAlert -> SBColor.Secondary_100
        isApproved -> SBColor.Success_100
        else -> SBColor.Primary_100
    }
    val iconTint = when {
        isRejected -> SBColor.Primary_550
        item.hasAlert -> SBColor.Secondary_500
        isApproved -> SBColor.Success_600
        else -> SBColor.Primary_550
    }
    val iconRes = when {
        isRejected || item.hasAlert -> R.drawable.ic_warning
        isApproved -> R.drawable.ic_check
        else -> R.drawable.ic_bar_chart
    }

    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = iconBg
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(iconRes),
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.outletName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                        Text(item.dateLabel, fontSize = 12.sp, color = SBColor.Grey_500)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when {
                        isApproved -> SBStatusBadge(
                            text = "Disetujui",
                            containerColor = SBColor.Success_100,
                            contentColor = SBColor.Success_600
                        )
                        isRejected -> SBStatusBadge(
                            text = "Ditolak",
                            containerColor = SBColor.Error_100,
                            contentColor = SBColor.Primary_550
                        )
                        item.hasAlert -> SBStatusBadge(
                            text = "Perlu ditinjau",
                            containerColor = SBColor.Warning_100,
                            contentColor = SBColor.Warning_600
                        )
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = "Lihat detail laporan",
                        tint = SBColor.Grey_400,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (isRejected && !item.reviewNote.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = SBColor.Error_100.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "Alasan tolak: ${item.reviewNote}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = SBColor.Primary_550,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (item.hasAlert && !item.anomalyReasonText.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = SBColor.Warning_100.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = item.anomalyReasonText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = SBColor.Warning_600,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Total omzet", fontSize = 11.sp, color = SBColor.Grey_500)
                    Text(formatRupiah(item.totalRevenue), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = SBColor.Grey_700)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${item.totalSold} pcs terjual", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SBColor.Grey_600)
                    Text(
                        text = if (item.damagedCount > 0) {
                            "Rusak ${item.damagedCount} • Biaya ${formatRupiah(item.totalExpense)}"
                        } else {
                            "Tunai ${formatRupiah(item.cashRevenue)}"
                        },
                        fontSize = 11.sp,
                        color = if (item.hasAlert || isRejected) SBColor.Primary_550 else SBColor.Grey_500
                    )
                }
            }
        }
    }
}

@Composable
internal fun BusinessSummaryItem(
    iconRes: Int,
    title: String,
    subtitle: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = SBColor.Primary_100
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = title,
                        tint = SBColor.Primary_550,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SBColor.Grey_700)
                Text(subtitle, fontSize = 12.sp, color = SBColor.Grey_500)
            }
        }
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

internal fun defaultReportPeriodSummary(): ReportPeriodSummaryUi = ReportPeriodSummaryUi(
    periodLabel = "30 hari",
    dateRangeText = "30 hari terakhir"
)
