package com.sudutcorp.sudutbulat.feature.distribution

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.Outlet

@Composable
internal fun RoutineProgressCard(
    completedCount: Int,
    totalActiveCount: Int,
    pendingCount: Int,
    onManagePresets: () -> Unit,
    onQuickCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (totalActiveCount > 0) {
        (completedCount.toFloat() / totalActiveCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val allDone = totalActiveCount > 0 && pendingCount == 0

    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (allDone) SBColor.Success_100.copy(alpha = 0.45f) else SBColor.Primary_100.copy(alpha = 0.55f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (allDone) SBColor.Success_300 else SBColor.Primary_200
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
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Distribusi rutin hari ini",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (allDone) SBColor.Success_600 else SBColor.Primary_600
                    )
                    Text(
                        text = "$completedCount / $totalActiveCount outlet terkirim",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onManagePresets,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (allDone) SBColor.Success_300 else SBColor.Primary_200),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = "Preset",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                    }
                    Button(
                        onClick = onQuickCreate,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SBColor.Primary_550,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Text(
                            text = "+ Kirim",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = if (allDone) SBColor.Success_500 else SBColor.Primary_550,
                trackColor = Color.White,
                strokeCap = StrokeCap.Round
            )

            Text(
                text = if (allDone) {
                    "Seluruh outlet aktif sudah menerima pengiriman rutin hari ini."
                } else {
                    "$pendingCount outlet aktif masih menunggu distribusi rutin hari ini."
                },
                fontSize = 12.sp,
                color = SBColor.Grey_600
            )
        }
    }
}

@Composable
internal fun PendingRoutineOutletCard(
    outlet: Outlet,
    onSendClick: () -> Unit,
    onEditPresetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presetCount = outlet.routinePreset.count { it.quantity > 0 }
    val presetTotalQty = outlet.routinePreset.sumOf { it.quantity }

    OutlinedCard(
        onClick = onSendClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, SBColor.Secondary_200)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = SBColor.Warning_100
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_store),
                        contentDescription = null,
                        tint = SBColor.Warning_600,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val title = if (outlet.name.startsWith("Outlet", ignoreCase = true)) {
                    outlet.name
                } else {
                    "Outlet ${outlet.name}"
                }
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SBColor.Grey_700,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (presetCount > 0) {
                        "Preset: $presetCount bahan • $presetTotalQty unit"
                    } else {
                        "Preset belum diatur"
                    },
                    fontSize = 12.sp,
                    color = if (presetCount > 0) SBColor.Grey_500 else SBColor.Warning_600,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onEditPresetClick,
                    shape = RoundedCornerShape(8.dp),
                    color = SBColor.Grey_100
                ) {
                    Text(
                        text = "Preset",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Grey_700,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    onClick = onSendClick,
                    shape = RoundedCornerShape(8.dp),
                    color = SBColor.Primary_100
                ) {
                    Text(
                        text = "Kirim",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)

@Composable
fun DistributionCardRow(
    card: DistributionCardUi,
    isActionLoading: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier,
    showTypeBadge: Boolean = false,
    showDateInTime: Boolean = false,
    onMarkArrived: (() -> Unit)? = null,
    onClick: () -> Unit = {}
) {
    val (iconBg, iconTint, borderColor) = when (card.status) {
        DistributionStatus.DRAFT -> Triple(SBColor.Warning_100, SBColor.Warning_600, SBColor.Secondary_200)
        DistributionStatus.SENT -> Triple(SBColor.Primary_100, SBColor.Primary_550, SBColor.Grey_100)
        DistributionStatus.ARRIVED -> Triple(SBColor.Secondary_100, SBColor.Primary_550, SBColor.Primary_200)
        DistributionStatus.RECEIVED -> Triple(SBColor.Success_100, SBColor.Success_600, SBColor.Grey_100)
        DistributionStatus.PARTIALLY_RECEIVED -> Triple(SBColor.Warning_100, SBColor.Warning_600, SBColor.Secondary_200)
        DistributionStatus.NOT_RECEIVED -> Triple(SBColor.Error_100, SBColor.Primary_550, SBColor.Primary_200)
        DistributionStatus.CANCELLED -> Triple(SBColor.Grey_100, SBColor.Grey_500, SBColor.Grey_100)
    }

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
                            painter = painterResource(R.drawable.ic_truck),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = iconTint
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.outletName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        DistributionStatusBadge(status = card.status)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showTypeBadge) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = if (card.type == DistributionType.ROUTINE) SBColor.Secondary_100 else SBColor.Grey_100
                            ) {
                                Text(
                                    text = card.type.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (card.type == DistributionType.ROUTINE) SBColor.Secondary_500 else SBColor.Grey_600,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val timeText = if (showDateInTime) card.timeLabel else card.todayTimeLabel
                        val methodSuffix = if (card.status != DistributionStatus.DRAFT) " • ${card.deliveryMethod.label}" else ""
                        Text(
                            text = "$timeText • ${card.createdByName}$methodSuffix",
                            fontSize = 12.sp,
                            color = SBColor.Grey_500,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val previewItems = card.items.take(3)
                if (previewItems.isEmpty()) {
                    Text(card.itemsSummary, fontSize = 12.sp, color = SBColor.Grey_600)
                } else {
                    previewItems.forEach { item ->
                        val hasDiscrepancy = item.quantityReceived != null && item.quantityReceived != item.quantitySent
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.materialName,
                                fontSize = 12.sp,
                                color = SBColor.Grey_600,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                text = if (item.quantityReceived != null) {
                                    "${item.quantityReceived}/${item.quantitySent} ${item.unitLabel}"
                                } else {
                                    "${item.quantitySent} ${item.unitLabel}"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (hasDiscrepancy) SBColor.Primary_550 else SBColor.Grey_700
                            )
                        }
                    }
                    if (card.items.size > 3) {
                        Text(
                            text = "+${card.items.size - 3} bahan lainnya • Total ${card.totalQuantity} unit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Grey_500
                        )
                    } else {
                        Text(
                            text = "Total ${card.totalQuantity} unit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SBColor.Grey_500
                        )
                    }
                }
            }

            val displayNote = card.confirmationNote?.takeIf { it.isNotBlank() } ?: card.note?.takeIf { it.isNotBlank() }
            if (displayNote != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = SBColor.Grey_100.copy(alpha = 0.7f)
                ) {
                    Text(
                        text = displayNote,
                        fontSize = 12.sp,
                        color = SBColor.Grey_600,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (!card.receiptPhotoUrl.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SBColor.Secondary_100
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gallery),
                            contentDescription = null,
                            tint = SBColor.Secondary_500,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Ada foto bukti penerimaan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Secondary_500
                        )
                    }
                }
            }

            if (card.status == DistributionStatus.DRAFT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Tolak", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SBColor.Primary_550)
                    }
                    Button(
                        onClick = onApprove,
                        enabled = !isActionLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SBColor.Primary_550),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Setujui & Kirim", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            } else if (card.status == DistributionStatus.SENT && onMarkArrived != null) {
                OutlinedButton(
                    onClick = onMarkArrived,
                    enabled = !isActionLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SBColor.Primary_200),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text(
                        text = "Tandai tiba di outlet",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = SBColor.Primary_550
                    )
                }
            }
        }
    }
}
