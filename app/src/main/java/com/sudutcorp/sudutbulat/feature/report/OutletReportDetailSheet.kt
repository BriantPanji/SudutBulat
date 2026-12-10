package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.core.components.SBBottomCtaBar
import com.sudutcorp.sudutbulat.core.components.SBDottedDivider
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBSectionCard
import com.sudutcorp.sudutbulat.core.components.SBStatusBadge
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.feature.outlet.OutletReportHistoryItemUi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutletReportDetailBottomSheet(
    item: OutletReportHistoryItemUi,
    outletName: String,
    isLoadingEdit: Boolean,
    onDismiss: () -> Unit,
    onEditClick: () -> Unit,
    onExportCsvClick: (() -> Unit)? = null
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Detail laporan harian",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = "${item.fullDateLabel} • ${item.timeLabel}",
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onExportCsvClick != null) {
                        SBCsvExportIconButton(
                            onClick = onExportCsvClick,
                            contentDescription = "Export laporan ini ke CSV"
                        )
                    }
                    SBStatusBadge(
                        text = if (item.isEditable) "Bisa diedit" else "Terkunci",
                        containerColor = if (item.isEditable) SBColor.Primary_100 else SBColor.Grey_100,
                        contentColor = if (item.isEditable) SBColor.Primary_550 else SBColor.Grey_500
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (item.reviewStatus != ReportReviewStatus.PENDING) {
                    val isRejected = item.reviewStatus == ReportReviewStatus.REJECTED
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (isRejected) SBColor.Error_100.copy(alpha = 0.7f) else SBColor.Success_100.copy(alpha = 0.7f)
                        ),
                        border = BorderStroke(1.dp, if (isRejected) SBColor.Primary_200 else SBColor.Success_300)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (isRejected) "Laporan ditolak Owner — perlu diperbaiki" else "Laporan telah disetujui Owner",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRejected) SBColor.Primary_550 else SBColor.Success_600
                            )
                            if (!item.reviewNote.isNullOrBlank()) {
                                Text(
                                    text = "Catatan Owner: \"${item.reviewNote}\"",
                                    fontSize = 12.sp,
                                    color = SBColor.Grey_700
                                )
                            }
                            if (!item.reviewedAtLabel.isNullOrBlank()) {
                                Text(
                                    text = "Ditinjau pada ${item.reviewedAtLabel}",
                                    fontSize = 11.sp,
                                    color = SBColor.Grey_500
                                )
                            }
                        }
                    }
                }

                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, SBColor.Grey_100)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SBKeyValueRow(label = "Outlet", value = outletName)
                        SBKeyValueRow(label = "Staf pengirim", value = item.createdByName)
                        SBKeyValueRow(label = "Produk terjual", value = "${formatDecimal(item.totalSold)} pcs")
                        SBKeyValueRow(label = "Penjualan tunai", value = formatRupiah(item.cashRevenue))
                        SBKeyValueRow(label = "Penjualan QRIS", value = formatRupiah(item.qrisRevenue))
                        SBDottedDivider(modifier = Modifier.padding(vertical = 2.dp))
                        SBKeyValueRow(
                            label = "Total omzet kotor",
                            value = formatRupiah(item.totalRevenue),
                            isBold = true
                        )
                    }
                }

                if (item.productLines.isNotEmpty()) {
                    SBSectionCard(title = "Rincian produk terjual") {
                        item.productLines.forEachIndexed { idx, prod ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = prod.productName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Grey_700
                                    )
                                    Text(
                                        text = "${prod.quantity} × ${formatRupiah(prod.price)}",
                                        fontSize = 12.sp,
                                        color = SBColor.Grey_500
                                    )
                                }
                                Text(
                                    text = formatRupiah(prod.subtotal),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Grey_700
                                )
                            }
                            if (idx < item.productLines.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            }
                        }
                    }
                }

                SBSectionCard(title = "Pengeluaran operasional") {
                    if (item.expenseLines.isEmpty()) {
                        Text(
                            text = "Tidak ada pengeluaran operasional yang dicatat.",
                            fontSize = 13.sp,
                            color = SBColor.Grey_500
                        )
                    } else {
                        item.expenseLines.forEachIndexed { idx, exp ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = exp.categoryLabel,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Grey_700
                                    )
                                    if (!exp.note.isNullOrBlank()) {
                                        Text(exp.note, fontSize = 12.sp, color = SBColor.Grey_500)
                                    }
                                }
                                Text(
                                    text = formatRupiah(exp.amount),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SBColor.Grey_700
                                )
                            }
                            if (idx < item.expenseLines.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            }
                        }
                        SBDottedDivider(modifier = Modifier.padding(vertical = 2.dp))
                        SBKeyValueRow(
                            label = "Total pengeluaran",
                            value = formatRupiah(item.totalExpense),
                            isBold = true
                        )
                    }
                }

                SBSectionCard(title = "Bahan mentah rusak") {
                    if (item.damagedLines.isEmpty()) {
                        Text(
                            text = "Tidak ada bahan rusak yang dilaporkan.",
                            fontSize = 13.sp,
                            color = SBColor.Grey_500
                        )
                    } else {
                        item.damagedLines.forEachIndexed { idx, dmg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = dmg.materialName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Grey_700
                                    )
                                    if (!dmg.note.isNullOrBlank()) {
                                        Text(dmg.note, fontSize = 12.sp, color = SBColor.Grey_500)
                                    }
                                }
                                SBStatusBadge(
                                    text = dmg.quantityText,
                                    containerColor = SBColor.Primary_100,
                                    contentColor = SBColor.Primary_550
                                )
                            }
                            if (idx < item.damagedLines.lastIndex) {
                                HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                            }
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SBColor.Success_100
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Estimasi setoran bersih",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Success_600
                            )
                            Text(
                                text = "Omzet dikurangi pengeluaran operasional",
                                fontSize = 11.sp,
                                color = SBColor.Success_500
                            )
                        }
                        Text(
                            text = formatRupiah(item.netDeposit),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SBColor.Success_600
                        )
                    }
                }
            }

            if (item.isEditable) {
                SBBottomCtaBar(
                    label = "Edit laporan ini",
                    isLoading = isLoadingEdit,
                    onClick = onEditClick
                )
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    color = SBColor.Grey_100
                ) {
                    Text(
                        text = "Laporan berusia lebih dari 3 hari terakhir tidak dapat diubah lagi.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Grey_600,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}
