package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.core.util.formatShortRupiah
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.feature.outlet.OutletReportHistoryItemUi

@Composable
internal fun OutletReportHistoryCard(
    item: OutletReportHistoryItemUi,
    isLoadingEdit: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.daysAgo == 0) SBColor.Primary_200 else SBColor.Grey_100
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.dateLabel,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Dikirim pkl ${item.timeLabel}",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when (item.reviewStatus) {
                        ReportReviewStatus.REJECTED -> SBStatusBadge(
                            text = "Ditolak Owner",
                            containerColor = SBColor.Error_100,
                            contentColor = SBColor.Primary_550
                        )
                        ReportReviewStatus.APPROVED -> SBStatusBadge(
                            text = "Disetujui",
                            containerColor = SBColor.Success_100,
                            contentColor = SBColor.Success_600
                        )
                        ReportReviewStatus.PENDING -> Unit
                    }
                    SBStatusBadge(
                        text = if (item.isEditable) "Bisa diedit" else "Terkunci (>3h)",
                        containerColor = if (item.isEditable) SBColor.Primary_100 else SBColor.Grey_100,
                        contentColor = if (item.isEditable) SBColor.Primary_550 else SBColor.Grey_500
                    )
                }
            }

            if (item.reviewStatus == ReportReviewStatus.REJECTED) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = SBColor.Error_100.copy(alpha = 0.7f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Catatan penolakan Owner:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                        Text(
                            text = item.reviewNote ?: "Mohon periksa kembali dan perbarui laporan ini.",
                            fontSize = 12.sp,
                            color = SBColor.Grey_700
                        )
                    }
                }
            }

            // Informasi Staf Pengirim
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = SBColor.Grey_100.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(26.dp),
                        shape = CircleShape,
                        color = SBColor.Secondary_100
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = item.createdByInitials,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                        }
                    }
                    Text(
                        text = "Pengirim: ${item.createdByName}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Grey_700,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                    Text(
                        text = formatRupiah(item.totalRevenue),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "Tunai ${formatShortRupiah(item.cashRevenue)} • QRIS ${formatShortRupiah(item.qrisRevenue)}",
                        fontSize = 11.sp,
                        color = SBColor.Grey_500
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${formatDecimal(item.totalSold)} pcs terjual",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = if (item.damagedCount > 0) {
                            "Biaya ${formatShortRupiah(item.totalExpense)} • Rusak ${item.damagedCount}"
                        } else {
                            "Biaya ${formatShortRupiah(item.totalExpense)}"
                        },
                        fontSize = 11.sp,
                        color = if (item.damagedCount >= 10) SBColor.Primary_550 else SBColor.Grey_500
                    )
                    Text(
                        text = "Setor ${formatShortRupiah(item.netDeposit)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Success_600
                    )
                }
            }

            if (item.isEditable) {
                val isRejected = item.reviewStatus == ReportReviewStatus.REJECTED
                OutlinedButton(
                    onClick = onEditClick,
                    enabled = !isLoadingEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isRejected) SBColor.Primary_550 else SBColor.Primary_200),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = when {
                            isLoadingEdit -> "Memuat data..."
                            isRejected -> "Perbaiki & kirim ulang"
                            else -> "Edit laporan"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550
                    )
                }
            }
        }
    }
}
