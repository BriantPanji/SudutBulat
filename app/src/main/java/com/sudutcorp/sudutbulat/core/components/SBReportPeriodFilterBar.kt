package com.sudutcorp.sudutbulat.core.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

const val REPORT_PERIOD_CUSTOM = "Custom"

val REPORT_PERIOD_PRESETS: List<Pair<String, String>> = listOf(
    "7 Hari" to "7 Hari",
    "30 Hari" to "30 Hari",
    "3 Bulan" to "3 Bulan",
    "6 Bulan" to "6 Bulan",
    "1 Tahun" to "1 Tahun"
)

private val CUSTOM_RANGE_SHORT_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM", Locale.forLanguageTag("id-ID"))
private val CUSTOM_RANGE_FULL_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.forLanguageTag("id-ID"))

fun formatCustomDateRangeSummary(startMillis: Long, endMillis: Long?): Pair<String, Long> {
    val rawStart = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val rawEnd = Instant.ofEpochMilli(endMillis ?: startMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val (start, end) = if (rawStart.isAfter(rawEnd)) rawEnd to rawStart else rawStart to rawEnd
    val days = (ChronoUnit.DAYS.between(start, end) + 1L).coerceAtLeast(1L)
    val text = when {
        start == end -> start.format(CUSTOM_RANGE_FULL_FMT)
        start.year == end.year -> "${start.format(CUSTOM_RANGE_SHORT_FMT)} – ${end.format(CUSTOM_RANGE_FULL_FMT)}"
        else -> "${start.format(CUSTOM_RANGE_FULL_FMT)} – ${end.format(CUSTOM_RANGE_FULL_FMT)}"
    }
    return text to days
}

/**
 * Horizontal period filter bar with 5 preset chips (7 Hari, 30 Hari, 3 Bulan, 6 Bulan, 1 Tahun)
 * plus a themed Custom date range chip and animated active-range banner.
 */
@Composable
fun SBReportPeriodFilterBar(
    selectedPeriod: String,
    customStartMillis: Long?,
    customEndMillis: Long?,
    onSelectPreset: (String) -> Unit,
    onOpenCustomPicker: () -> Unit,
    onClearCustomRange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCustomActive = selectedPeriod.equals(REPORT_PERIOD_CUSTOM, ignoreCase = true) &&
        customStartMillis != null

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            REPORT_PERIOD_PRESETS.forEach { (key, label) ->
                val isSelected = !isCustomActive && selectedPeriod.equals(key, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectPreset(key) },
                    label = {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    shape = RoundedCornerShape(9.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SBColor.Grey_700,
                        selectedLabelColor = Color.White,
                        containerColor = SBColor.Grey_100,
                        labelColor = SBColor.Grey_600
                    ),
                    border = null
                )
            }

            FilterChip(
                selected = isCustomActive,
                onClick = onOpenCustomPicker,
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.calendar),
                        contentDescription = null,
                        tint = if (isCustomActive) Color.White else SBColor.Primary_550,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = "Custom",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                shape = RoundedCornerShape(9.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SBColor.Primary_550,
                    selectedLabelColor = Color.White,
                    containerColor = Color.White,
                    labelColor = SBColor.Grey_700
                ),
                border = if (isCustomActive) null else BorderStroke(1.dp, SBColor.Grey_200)
            )
        }

        AnimatedVisibility(
            visible = isCustomActive,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            customStartMillis?.let { start ->
                val (rangeLabel, daysCount) = remember(start, customEndMillis) {
                    formatCustomDateRangeSummary(start, customEndMillis)
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenCustomPicker),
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
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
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
                                color = SBColor.Primary_600,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Ubah",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SBColor.Primary_550
                            )
                            Surface(
                                onClick = onClearCustomRange,
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = "Hapus rentang custom",
                                    tint = SBColor.Primary_550,
                                    modifier = Modifier.padding(5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
