package com.sudutcorp.sudutbulat.feature.stock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.DistributionStatusBadge
import com.sudutcorp.sudutbulat.core.components.SBDistributionReceiptPhotoCard
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.feature.outlet.OutletDistributionUi

@Composable
internal fun OutletDistributionCard(
    dist: OutletDistributionUi,
    isActionLoading: Boolean,
    onClick: () -> Unit,
    onConfirmClick: () -> Unit,
    onCancelRequestClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (iconBg, iconTint, borderColor) = when (dist.status) {
        DistributionStatus.DRAFT -> Triple(SBColor.Warning_100, SBColor.Warning_600, SBColor.Secondary_200)
        DistributionStatus.SENT -> Triple(SBColor.Primary_100, SBColor.Primary_550, SBColor.Primary_200)
        DistributionStatus.ARRIVED -> Triple(SBColor.Secondary_100, SBColor.Primary_550, SBColor.Primary_400)
        DistributionStatus.RECEIVED -> Triple(SBColor.Success_100, SBColor.Success_600, SBColor.Grey_100)
        DistributionStatus.PARTIALLY_RECEIVED -> Triple(SBColor.Warning_100, SBColor.Warning_600, SBColor.Secondary_200)
        DistributionStatus.NOT_RECEIVED -> Triple(SBColor.Error_100, SBColor.Primary_550, SBColor.Primary_200)
        DistributionStatus.CANCELLED -> Triple(SBColor.Grey_100, SBColor.Grey_500, SBColor.Grey_100)
    }
    val iconRes = if (dist.type == DistributionType.ROUTINE) R.drawable.ic_truck else R.drawable.ic_box

    OutlinedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = if (dist.type == DistributionType.ROUTINE) SBColor.Secondary_100 else SBColor.Grey_100
                            ) {
                                Text(
                                    text = dist.type.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dist.type == DistributionType.ROUTINE) SBColor.Secondary_500 else SBColor.Grey_600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = dist.timeLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Grey_700,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DistributionStatusBadge(status = dist.status)
                    }
                    val methodSuffix = if (dist.status != DistributionStatus.DRAFT) " • ${dist.deliveryMethod.label}" else ""
                    Text(
                        text = if (dist.createdByName.isNotBlank()) {
                            "Oleh ${dist.createdByName} • ${dist.items.size} bahan$methodSuffix"
                        } else {
                            "${dist.items.size} bahan$methodSuffix"
                        },
                        fontSize = 12.sp,
                        color = SBColor.Grey_500,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val previewItems = dist.items.take(3)
                previewItems.forEach { item ->
                    val hasDiscrepancy = item.quantityReceived != null && item.quantityReceived != item.quantitySent
                    val qtyText = if (item.quantityReceived != null) {
                        "${item.quantityReceived}/${item.quantitySent} ${item.unitLabel}"
                    } else {
                        "${item.quantitySent} ${item.unitLabel}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.materialName,
                            fontSize = 13.sp,
                            color = SBColor.Grey_600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = qtyText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasDiscrepancy) SBColor.Primary_550 else SBColor.Grey_700
                        )
                    }
                }
                val summaryFooter = if (dist.items.size > 3) {
                    "+${dist.items.size - 3} bahan lainnya • Total ${dist.totalSent} unit"
                } else {
                    "Total ${dist.totalSent} unit"
                }
                Text(
                    text = summaryFooter,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SBColor.Grey_500
                )
            }

            val displayNote = dist.confirmationNote?.takeIf { it.isNotBlank() }
                ?: dist.note?.takeIf { it.isNotBlank() }
            if (displayNote != null) {
                val isIssueNote = !dist.confirmationNote.isNullOrBlank() &&
                    (dist.status == DistributionStatus.CANCELLED || dist.status == DistributionStatus.NOT_RECEIVED)
                val noteBg = when {
                    isIssueNote -> SBColor.Error_100
                    !dist.confirmationNote.isNullOrBlank() && dist.status == DistributionStatus.PARTIALLY_RECEIVED -> SBColor.Warning_100
                    else -> SBColor.Grey_100.copy(alpha = 0.7f)
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = noteBg
                ) {
                    Text(
                        text = displayNote,
                        fontSize = 12.sp,
                        color = SBColor.Grey_700,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            when (dist.status) {
                DistributionStatus.SENT,
                DistributionStatus.ARRIVED -> {
                    Button(
                        onClick = onConfirmClick,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (dist.status == DistributionStatus.ARRIVED) {
                                    "Konfirmasi sekarang (sudah tiba)"
                                } else {
                                    "Konfirmasi penerimaan"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                DistributionStatus.DRAFT -> {
                    OutlinedButton(
                        onClick = onCancelRequestClick,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SBColor.Primary_200)
                    ) {
                        Text(
                            text = "Batalkan permintaan",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutletDistributionDetailSheet(
    dist: OutletDistributionUi,
    isActionLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirmClick: () -> Unit,
    onCancelRequestClick: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Distribusi ${dist.type.label}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = dist.timeLabel,
                        fontSize = 12.sp,
                        color = SBColor.Grey_500
                    )
                }
                DistributionStatusBadge(status = dist.status)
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
                    SBKeyValueRow(label = "Dibuat oleh", value = dist.createdByName.ifBlank { "Gudang" })
                    if (dist.status != DistributionStatus.DRAFT) {
                        SBKeyValueRow(label = "Metode pengiriman", value = dist.deliveryMethod.label)
                    }
                    dist.sentTimeLabel?.let { SBKeyValueRow(label = "Waktu dikirim", value = it) }
                    dist.arrivedTimeLabel?.let { SBKeyValueRow(label = "Tiba di outlet", value = it) }
                    dist.confirmedTimeLabel?.let { SBKeyValueRow(label = "Waktu dikonfirmasi", value = it) }
                    dist.confirmedByName?.let { SBKeyValueRow(label = "Dikonfirmasi oleh", value = it) }
                }
            }

            Text(
                text = "Rincian bahan (${dist.items.size} item • ${dist.totalSent} unit)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700
            )

            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, SBColor.Grey_100)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    dist.items.forEachIndexed { idx, item ->
                        val diff = item.quantityReceived?.let { item.quantitySent - it }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = item.materialName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SBColor.Grey_700
                                )
                                if (!item.note.isNullOrBlank()) {
                                    Text(item.note, fontSize = 11.sp, color = SBColor.Grey_500)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (item.quantityReceived != null) {
                                        "${item.quantityReceived}/${item.quantitySent} ${item.unitLabel}"
                                    } else {
                                        "${item.quantitySent} ${item.unitLabel}"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (diff != null && diff > 0) SBColor.Primary_550 else SBColor.Grey_700
                                )
                                if (diff != null && diff != 0) {
                                    Text(
                                        text = if (diff > 0) "Kurang $diff ${item.unitLabel}" else "Lebih ${-diff} ${item.unitLabel}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SBColor.Warning_600
                                    )
                                }
                            }
                        }
                        if (idx < dist.items.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                        }
                    }
                }
            }

            if (!dist.note.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SBColor.Grey_100
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (dist.type == DistributionType.ADDITIONAL) "Catatan permintaan" else "Catatan pengiriman",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_500
                        )
                        Text(dist.note, fontSize = 13.sp, color = SBColor.Grey_700)
                    }
                }
            }

            if (!dist.confirmationNote.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (dist.status == DistributionStatus.CANCELLED || dist.status == DistributionStatus.NOT_RECEIVED) {
                        SBColor.Error_100
                    } else {
                        SBColor.Secondary_100
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (dist.status == DistributionStatus.CANCELLED) "Alasan pembatalan" else "Catatan konfirmasi",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_600
                        )
                        Text(dist.confirmationNote, fontSize = 13.sp, color = SBColor.Grey_700)
                    }
                }
            }

            if (!dist.receiptPhotoUrl.isNullOrBlank()) {
                SBDistributionReceiptPhotoCard(photoUrl = dist.receiptPhotoUrl)
            }

            when (dist.status) {
                DistributionStatus.SENT,
                DistributionStatus.ARRIVED -> {
                    Button(
                        onClick = onConfirmClick,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550)
                    ) {
                        Text("Konfirmasi penerimaan", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                DistributionStatus.DRAFT -> {
                    OutlinedButton(
                        onClick = onCancelRequestClick,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SBColor.Primary_200)
                    ) {
                        Text(
                            text = "Batalkan permintaan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Primary_550
                        )
                    }
                }
                else -> Unit
            }
        }
    }
}
