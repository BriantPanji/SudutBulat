package com.sudutcorp.sudutbulat.core.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
private val RANGE_SHEET_DATE_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd MMM yyyy", ID_LOCALE)
private val MONTH_YEAR_HEADER_FMT: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMMM yyyy", ID_LOCALE)
private val WEEKDAY_HEADERS: List<String> = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private enum class ActiveRangeField { START, END }

private fun Long.utcMillisToLocalDate(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun LocalDate.toUtcMidnightMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/**
 * Custom-built, themed date range picker bottom sheet for SudutBulat:
 * - Tappable "Dari tanggal" & "Sampai tanggal" cards with clear active focus indicator.
 * - Month/Year quick-jump selector + prev/next month arrows (no endless scrolling).
 * - Future dates disabled; supports both single-day and multi-day ranges.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SBDateRangePickerSheet(
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    onDismiss: () -> Unit,
    onConfirm: (startMillis: Long, endMillis: Long) -> Unit,
    modifier: Modifier = Modifier,
    onReset: (() -> Unit)? = null,
    title: String = "Pilih Rentang Waktu"
) {
    val today = remember { LocalDate.now() }
    val currentYm = remember(today) { YearMonth.from(today) }

    var startDate by remember(initialStartMillis) {
        mutableStateOf(initialStartMillis?.utcMillisToLocalDate())
    }
    var endDate by remember(initialEndMillis) {
        mutableStateOf(initialEndMillis?.utcMillisToLocalDate())
    }
    var activeField by rememberSaveable { mutableStateOf(ActiveRangeField.START) }
    var displayedYear by rememberSaveable {
        mutableStateOf((initialStartMillis?.utcMillisToLocalDate() ?: today).year)
    }
    var displayedMonth by rememberSaveable {
        mutableStateOf((initialStartMillis?.utcMillisToLocalDate() ?: today).monthValue)
    }
    var showMonthYearPicker by rememberSaveable { mutableStateOf(false) }

    val displayedYm = remember(displayedYear, displayedMonth) {
        YearMonth.of(displayedYear, displayedMonth)
    }

    val effectiveEnd = endDate ?: startDate
    val selectedDaysCount = remember(startDate, effectiveEnd) {
        val s = startDate
        val e = effectiveEnd
        if (s == null || e == null) null
        else (ChronoUnit.DAYS.between(s, e) + 1L).coerceAtLeast(1L)
    }

    fun jumpToMonth(ym: YearMonth) {
        val clamped = if (ym.isAfter(currentYm)) currentYm else ym
        displayedYear = clamped.year
        displayedMonth = clamped.monthValue
    }

    fun onDaySelected(picked: LocalDate) {
        if (activeField == ActiveRangeField.START) {
            val currentEnd = endDate
            if (currentEnd != null && picked.isAfter(currentEnd)) {
                startDate = picked
                endDate = null
            } else {
                startDate = picked
            }
            activeField = ActiveRangeField.END
        } else {
            val currentStart = startDate
            if (currentStart == null) {
                startDate = picked
                activeField = ActiveRangeField.END
            } else if (picked.isBefore(currentStart)) {
                // Auto-swap cleanly when end date is earlier than start date
                endDate = currentStart
                startDate = picked
            } else {
                endDate = picked
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SBColor.Grey_700
                    )
                    Text(
                        text = if (activeField == ActiveRangeField.START) {
                            "Langkah 1: Pilih tanggal mulai"
                        } else {
                            "Langkah 2: Pilih tanggal akhir (ketuk kartu untuk ubah)"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = SBColor.Primary_550
                    )
                }
                if (selectedDaysCount != null) {
                    SBStatusBadge(
                        text = "$selectedDaysCount hari",
                        containerColor = SBColor.Primary_100,
                        contentColor = SBColor.Primary_550
                    )
                }
            }

            // Interactive Start & End Date Selector Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RangeSlotCard(
                    label = "Dari tanggal",
                    value = startDate?.format(RANGE_SHEET_DATE_FMT) ?: "Pilih tanggal",
                    isFilled = startDate != null,
                    isActive = activeField == ActiveRangeField.START,
                    onClick = {
                        activeField = ActiveRangeField.START
                        showMonthYearPicker = false
                        startDate?.let { jumpToMonth(YearMonth.from(it)) }
                    },
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = SBColor.Grey_400,
                    modifier = Modifier.size(16.dp)
                )
                RangeSlotCard(
                    label = "Sampai tanggal",
                    value = endDate?.format(RANGE_SHEET_DATE_FMT)
                        ?: startDate?.format(RANGE_SHEET_DATE_FMT)
                        ?: "Pilih tanggal",
                    isFilled = endDate != null || startDate != null,
                    isActive = activeField == ActiveRangeField.END,
                    onClick = {
                        activeField = ActiveRangeField.END
                        showMonthYearPicker = false
                        (endDate ?: startDate)?.let { jumpToMonth(YearMonth.from(it)) }
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            // Month & Year Navigation Bar
            val canGoNext = displayedYm.isBefore(currentYm)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = {
                        if (showMonthYearPicker) {
                            displayedYear = (displayedYear - 1).coerceAtLeast(2020)
                        } else {
                            jumpToMonth(displayedYm.minusMonths(1))
                        }
                    },
                    shape = CircleShape,
                    color = SBColor.Grey_100,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = "Sebelumnya",
                            tint = SBColor.Grey_700,
                            modifier = Modifier
                                .size(16.dp)
                                .rotate(180f)
                        )
                    }
                }

                Surface(
                    onClick = { showMonthYearPicker = !showMonthYearPicker },
                    shape = RoundedCornerShape(10.dp),
                    color = if (showMonthYearPicker) SBColor.Primary_100 else SBColor.Grey_100,
                    border = if (showMonthYearPicker) BorderStroke(1.dp, SBColor.Primary_300) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showMonthYearPicker) {
                                "Pilih Bulan • $displayedYear"
                            } else {
                                displayedYm.atDay(1).format(MONTH_YEAR_HEADER_FMT)
                                    .replaceFirstChar { it.titlecase(ID_LOCALE) }
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (showMonthYearPicker) SBColor.Primary_550 else SBColor.Grey_700
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = "Pilih bulan atau tahun",
                            tint = if (showMonthYearPicker) SBColor.Primary_550 else SBColor.Grey_600,
                            modifier = Modifier
                                .size(14.dp)
                                .rotate(if (showMonthYearPicker) -90f else 90f)
                        )
                    }
                }

                val canStepForward = if (showMonthYearPicker) displayedYear < today.year else canGoNext
                Surface(
                    onClick = {
                        if (showMonthYearPicker) {
                            if (displayedYear < today.year) {
                                displayedYear += 1
                                if (displayedYear == today.year && displayedMonth > today.monthValue) {
                                    displayedMonth = today.monthValue
                                }
                            }
                        } else if (canGoNext) {
                            jumpToMonth(displayedYm.plusMonths(1))
                        }
                    },
                    enabled = canStepForward,
                    shape = CircleShape,
                    color = if (canStepForward) SBColor.Grey_100 else SBColor.Grey_100.copy(alpha = 0.4f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right),
                            contentDescription = "Berikutnya",
                            tint = if (canStepForward) SBColor.Grey_700 else SBColor.Grey_300,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Calendar Grid OR Month/Year Quick-Jump Picker
            if (showMonthYearPicker) {
                MonthYearQuickPicker(
                    selectedYear = displayedYear,
                    selectedMonth = displayedMonth,
                    today = today,
                    onYearSelected = { yr ->
                        displayedYear = yr
                        if (yr == today.year && displayedMonth > today.monthValue) {
                            displayedMonth = today.monthValue
                        }
                    },
                    onMonthSelected = { month ->
                        displayedMonth = month
                        showMonthYearPicker = false
                    },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            } else {
                CalendarMonthGrid(
                    yearMonth = displayedYm,
                    today = today,
                    startDate = startDate,
                    endDate = effectiveEnd,
                    onDayClick = ::onDaySelected,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = SBColor.Grey_100)

            // Bottom Action Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onReset != null && (initialStartMillis != null || startDate != null)) {
                    TextButton(
                        onClick = {
                            startDate = null
                            endDate = null
                            activeField = ActiveRangeField.START
                            onReset()
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(
                            text = "Reset",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_600
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SBColor.Grey_200)
                    ) {
                        Text(
                            text = "Batal",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SBColor.Grey_600
                        )
                    }
                }

                Button(
                    onClick = {
                        val s = startDate ?: return@Button
                        val e = endDate ?: s
                        val (orderedStart, orderedEnd) = if (s.isAfter(e)) e to s else s to e
                        onConfirm(orderedStart.toUtcMidnightMillis(), orderedEnd.toUtcMidnightMillis())
                    },
                    enabled = startDate != null,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Primary_550,
                        contentColor = Color.White,
                        disabledContainerColor = SBColor.Grey_200,
                        disabledContentColor = SBColor.Grey_500
                    )
                ) {
                    Text(
                        text = if (selectedDaysCount != null) {
                            "Terapkan ($selectedDaysCount hari)"
                        } else {
                            "Terapkan Rentang"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RangeSlotCard(
    label: String,
    value: String,
    isFilled: Boolean,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = when {
            isActive -> SBColor.Primary_100.copy(alpha = 0.6f)
            isFilled -> Color.White
            else -> SBColor.Grey_100.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = when {
                isActive -> SBColor.Primary_550
                isFilled -> SBColor.Grey_300
                else -> SBColor.Grey_200
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = if (isActive) SBColor.Primary_550 else SBColor.Grey_500,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                )
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SBColor.Primary_550)
                    )
                }
            }
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isFilled) SBColor.Grey_700 else SBColor.Grey_400,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MonthYearQuickPicker(
    selectedYear: Int,
    selectedMonth: Int,
    today: LocalDate,
    onYearSelected: (Int) -> Unit,
    onMonthSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val years = remember(today.year) { (2020..today.year).toList() }
    val yearScrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        yearScrollState.scrollTo(yearScrollState.maxValue)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(276.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Horizontal Year Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(yearScrollState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            years.forEach { year ->
                val isSelected = year == selectedYear
                Surface(
                    onClick = { onYearSelected(year) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) SBColor.Primary_550 else SBColor.Grey_100
                ) {
                    Text(
                        text = year.toString(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) Color.White else SBColor.Grey_600,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // 4x3 Month Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 3) {
                        val monthNum = row * 3 + col + 1
                        val isFuture = selectedYear > today.year ||
                            (selectedYear == today.year && monthNum > today.monthValue)
                        val isSelected = monthNum == selectedMonth
                        val monthName = remember(monthNum) {
                            Month.of(monthNum).getDisplayName(TextStyle.SHORT, ID_LOCALE)
                                .replaceFirstChar { it.titlecase(ID_LOCALE) }
                        }

                        Surface(
                            onClick = { if (!isFuture) onMonthSelected(monthNum) },
                            enabled = !isFuture,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isSelected -> SBColor.Primary_100
                                isFuture -> SBColor.Grey_100.copy(alpha = 0.45f)
                                else -> SBColor.Grey_100
                            },
                            border = if (isSelected) BorderStroke(1.5.dp, SBColor.Primary_550) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = monthName,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = when {
                                        isSelected -> SBColor.Primary_550
                                        isFuture -> SBColor.Grey_300
                                        else -> SBColor.Grey_700
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthGrid(
    yearMonth: YearMonth,
    today: LocalDate,
    startDate: LocalDate?,
    endDate: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val firstDayOfMonth = remember(yearMonth) { yearMonth.atDay(1) }
    val leadingBlanks = remember(firstDayOfMonth) { firstDayOfMonth.dayOfWeek.value - 1 } // Mon = 0 .. Sun = 6
    val daysInMonth = remember(yearMonth) { yearMonth.lengthOfMonth() }
    val totalRows = remember(leadingBlanks, daysInMonth) { (leadingBlanks + daysInMonth + 6) / 7 }
    val hasMultiDayRange = startDate != null && endDate != null && startDate != endDate

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(276.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth()) {
            WEEKDAY_HEADERS.forEach { dayName ->
                Text(
                    text = dayName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SBColor.Grey_500,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Day rows
        for (week in 0 until totalRows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (dow in 0 until 7) {
                    val dayNum = week * 7 + dow - leadingBlanks + 1
                    if (dayNum !in 1..daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        val date = yearMonth.atDay(dayNum)
                        val isFuture = date.isAfter(today)
                        val isStart = date == startDate
                        val isEnd = date == endDate
                        val isEndpoint = isStart || isEnd
                        val isInRange = startDate != null && endDate != null &&
                            date.isAfter(startDate) && date.isBefore(endDate)
                        val isToday = date == today

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Connected range ribbon behind endpoints and middle cells
                            if (hasMultiDayRange && (isInRange || isStart || isEnd)) {
                                Row(modifier = Modifier.fillMaxWidth().height(34.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .background(
                                                if (isInRange || isEnd) SBColor.Primary_100 else Color.Transparent
                                            )
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(34.dp)
                                            .background(
                                                if (isInRange || isStart) SBColor.Primary_100 else Color.Transparent
                                            )
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isEndpoint) SBColor.Primary_550 else Color.Transparent)
                                    .then(
                                        if (isToday && !isEndpoint) {
                                            Modifier.border(1.5.dp, SBColor.Primary_550, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable(enabled = !isFuture) { onDayClick(date) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = when {
                                        isEndpoint || isToday -> FontWeight.Bold
                                        isInRange -> FontWeight.SemiBold
                                        else -> FontWeight.Medium
                                    },
                                    color = when {
                                        isEndpoint -> Color.White
                                        isFuture -> SBColor.Grey_300
                                        isInRange -> SBColor.Primary_600
                                        isToday -> SBColor.Primary_550
                                        else -> SBColor.Grey_700
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
