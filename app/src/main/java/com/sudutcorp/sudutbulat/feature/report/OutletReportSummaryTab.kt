package com.sudutcorp.sudutbulat.feature.report

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.components.SBDateRangePickerSheet
import com.sudutcorp.sudutbulat.core.components.SBDottedDivider
import com.sudutcorp.sudutbulat.core.components.SBKeyValueRow
import com.sudutcorp.sudutbulat.core.components.SBReportPeriodFilterBar
import com.sudutcorp.sudutbulat.core.components.SBSectionCard
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.feature.outlet.OutletReportPeriodSummaryUi

@Composable
internal fun OutletReportSummaryTabContent(
    selectedPeriod: String,
    customStartMillis: Long?,
    customEndMillis: Long?,
    summary: OutletReportPeriodSummaryUi,
    onSelectPeriod: (String) -> Unit,
    onSelectCustomRange: (Long?, Long?) -> Unit,
    onSeeHistoryClick: () -> Unit
) {
    var showCustomRangePicker by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SBReportPeriodFilterBar(
            selectedPeriod = selectedPeriod,
            customStartMillis = customStartMillis,
            customEndMillis = customEndMillis,
            onSelectPreset = onSelectPeriod,
            onOpenCustomPicker = { showCustomRangePicker = true },
            onClearCustomRange = { onSelectCustomRange(null, null) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Estimasi setoran bersih (${summary.periodLabel})",
                color = SBColor.Grey_600,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = summary.netRevenueText,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SBColor.Grey_700
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.arrow_up),
                    contentDescription = null,
                    tint = if (summary.isPositiveDelta) SBColor.Success_600 else SBColor.Warning_600,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = summary.deltaText,
                    color = if (summary.isPositiveDelta) SBColor.Success_600 else SBColor.Warning_600,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Tren Penjualan 7 Hari Terakhir
        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, SBColor.Grey_100)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Tren penjualan (${summary.periodLabel})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = SBColor.Grey_700
                        )
                        Text(
                            text = summary.dateRangeText,
                            fontSize = 12.sp,
                            color = SBColor.Grey_500
                        )
                    }
                    Text(
                        text = "${summary.reportCount} laporan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SBColor.Primary_550
                    )
                }

                val bars = summary.trendBars
                if (bars.isNotEmpty()) {
                    val isScrollableChart = bars.size > 7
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
                        bars.forEachIndexed { idx, (day, heightFraction) ->
                            val isTodayBar = idx == bars.lastIndex
                            val barColor = if (isTodayBar) SBColor.Primary_550 else SBColor.Tertiary_100
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = (if (isScrollableChart) Modifier.width(42.dp) else Modifier.weight(1f))
                                    .fillMaxHeight()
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
                                            .fillMaxHeight(heightFraction)
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(barColor)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = day,
                                    fontSize = 11.sp,
                                    fontWeight = if (isTodayBar) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isTodayBar) SBColor.Primary_550 else SBColor.Grey_500,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ringkasan Operasional (Seperti Layar Owner)
        SBSectionCard(
            title = "Ringkasan operasional",
            actionText = "Riwayat",
            onActionClick = onSeeHistoryClick
        ) {
            SummaryMetricRow(
                iconRes = R.drawable.ic_store,
                title = "Total penjualan kotor",
                subtitle = summary.totalProductsSoldText,
                value = summary.totalSalesValueText,
                valueColor = SBColor.Grey_700
            )
            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
            SummaryMetricRow(
                iconRes = R.drawable.ic_wallet,
                title = "Biaya operasional",
                subtitle = summary.operationalCostPercentText,
                value = summary.operationalCostValueText,
                valueColor = SBColor.Grey_700
            )
            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
            SummaryMetricRow(
                iconRes = R.drawable.ic_bar_chart,
                title = "Estimasi setoran bersih",
                subtitle = "Omzet dikurangi biaya operasional",
                value = summary.estimatedProfitValueText,
                valueColor = SBColor.Success_600
            )
        }

        SBSectionCard(title = "Rincian pembayaran & biaya") {
            SBKeyValueRow(label = "Penjualan tunai", value = summary.cashSalesText)
            SBKeyValueRow(label = "Penjualan QRIS", value = summary.qrisSalesText)
            SBDottedDivider(modifier = Modifier.padding(vertical = 2.dp))
            SBKeyValueRow(label = "Gas & bahan bakar", value = summary.gasExpenseText)
            SBKeyValueRow(label = "Plastik & tusuk", value = summary.plasticExpenseText)
            SBKeyValueRow(label = "Biaya lainnya", value = summary.otherExpenseText)
        }

        if (summary.damagedItems.isNotEmpty()) {
            SBSectionCard(title = "Rekap bahan mentah rusak") {
                summary.damagedItems.forEachIndexed { idx, dmg ->
                    SBKeyValueRow(label = dmg.name, value = dmg.quantityText)
                    if (idx < summary.damagedItems.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)
                    }
                }
            }
        }
    }

    if (showCustomRangePicker) {
        SBDateRangePickerSheet(
            initialStartMillis = customStartMillis,
            initialEndMillis = customEndMillis,
            onDismiss = { showCustomRangePicker = false },
            onConfirm = { startMs, endMs ->
                onSelectCustomRange(startMs, endMs)
                showCustomRangePicker = false
            },
            onReset = {
                onSelectCustomRange(null, null)
                showCustomRangePicker = false
            }
        )
    }
}

@Composable
private fun SummaryMetricRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f).padding(end = 10.dp)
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
