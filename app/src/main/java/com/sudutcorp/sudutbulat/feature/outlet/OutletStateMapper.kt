package com.sudutcorp.sudutbulat.feature.outlet

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.core.util.formatDecimal
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.core.util.formatShortRupiah
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.Material
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.remote.MAX_REPORT_CREATE_DAYS_BACK
import com.sudutcorp.sudutbulat.data.remote.MAX_REPORT_EDIT_DAYS_BACK
import com.sudutcorp.sudutbulat.data.remote.calendarDaysBetween
import com.sudutcorp.sudutbulat.feature.owner.DamagedSummaryItemUi
import com.sudutcorp.sudutbulat.feature.owner.ReportDamagedLineUi
import com.sudutcorp.sudutbulat.feature.owner.ReportExpenseLineUi
import com.sudutcorp.sudutbulat.feature.owner.ReportProductLineUi
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun isSameCalendarDay(a: Timestamp, b: Timestamp): Boolean {
    val calA = Calendar.getInstance().apply { time = a.toDate() }
    val calB = Calendar.getInstance().apply { time = b.toDate() }
    return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
        calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
}

internal fun calendarDayBounds(reference: Timestamp): Pair<Timestamp, Timestamp> {
    val start = Calendar.getInstance().apply {
        time = reference.toDate()
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = Calendar.getInstance().apply {
        time = reference.toDate()
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    return Timestamp(start.time) to Timestamp(end.time)
}

internal fun resolveConfirmationStatus(sentAndReceived: List<Pair<Int, Int>>): DistributionStatus = when {
    sentAndReceived.isEmpty() -> DistributionStatus.RECEIVED
    sentAndReceived.all { (_, rec) -> rec <= 0 } -> DistributionStatus.NOT_RECEIVED
    sentAndReceived.all { (sent, rec) -> rec >= sent } -> DistributionStatus.RECEIVED
    else -> DistributionStatus.PARTIALLY_RECEIVED
}

internal fun filterOutletDistributions(
    distributions: List<OutletDistributionUi>,
    filter: OutletStockFilter,
    searchQuery: String
): List<OutletDistributionUi> {
    val q = searchQuery.trim().lowercase(Locale.ROOT)
    return distributions.filter { dist ->
        val matchesStatus = when (filter) {
            OutletStockFilter.ALL -> true
            OutletStockFilter.NEED_CONFIRM -> dist.status == DistributionStatus.SENT || dist.status == DistributionStatus.ARRIVED
            OutletStockFilter.REQUEST -> dist.status == DistributionStatus.DRAFT
            OutletStockFilter.DONE -> dist.status == DistributionStatus.RECEIVED ||
                dist.status == DistributionStatus.PARTIALLY_RECEIVED ||
                dist.status == DistributionStatus.NOT_RECEIVED ||
                dist.status == DistributionStatus.CANCELLED
        }
        if (!matchesStatus) return@filter false
        if (q.isBlank()) return@filter true

        dist.createdByName.lowercase(Locale.ROOT).contains(q) ||
            dist.type.label.lowercase(Locale.ROOT).contains(q) ||
            dist.deliveryMethod.label.lowercase(Locale.ROOT).contains(q) ||
            (dist.note?.lowercase(Locale.ROOT)?.contains(q) == true) ||
            (dist.confirmationNote?.lowercase(Locale.ROOT)?.contains(q) == true) ||
            dist.items.any { item ->
                item.materialName.lowercase(Locale.ROOT).contains(q) ||
                    (item.note?.lowercase(Locale.ROOT)?.contains(q) == true)
            }
    }.sortedByDescending { it.status == DistributionStatus.ARRIVED }
}

internal fun isReportEditable(
    reportDate: Timestamp,
    reference: Timestamp = Timestamp.now(),
    reviewStatus: ReportReviewStatus = ReportReviewStatus.PENDING
): Boolean {
    if (reviewStatus == ReportReviewStatus.REJECTED) return true
    val daysAgo = calendarDaysBetween(reportDate, reference)
    return daysAgo in 0..MAX_REPORT_EDIT_DAYS_BACK
}

internal fun isReportDateCreatable(
    targetDate: Timestamp,
    existingReports: List<DailyReport>,
    reference: Timestamp = Timestamp.now()
): Boolean {
    val daysAgo = calendarDaysBetween(targetDate, reference)
    if (daysAgo !in 0..MAX_REPORT_CREATE_DAYS_BACK) return false
    return existingReports.none { isSameCalendarDay(it.date, targetDate) }
}

internal fun buildReportDateCandidates(
    existingReports: List<DailyReport>,
    reference: Timestamp = Timestamp.now()
): List<ReportDateCandidateUi> {
    val idLocale = Locale.forLanguageTag("id-ID")
    val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val shortFmt = SimpleDateFormat("dd MMM", idLocale)
    val dayNameFmt = SimpleDateFormat("EEE, dd MMM", idLocale)

    return (0..MAX_REPORT_CREATE_DAYS_BACK).map { daysAgo ->
        val cal = Calendar.getInstance().apply {
            time = reference.toDate()
            add(Calendar.DAY_OF_YEAR, -daysAgo)
        }
        val ts = Timestamp(cal.time)
        val shortDate = shortFmt.format(cal.time)
        val label = when (daysAgo) {
            0 -> "Hari ini ($shortDate)"
            1 -> "Kemarin ($shortDate)"
            else -> dayNameFmt.format(cal.time)
        }
        val shortLabel = when (daysAgo) {
            0 -> "Hari ini"
            1 -> "Kemarin"
            else -> dayNameFmt.format(cal.time)
        }
        val hasReport = existingReports.any { isSameCalendarDay(it.date, ts) }
        ReportDateCandidateUi(
            timestamp = ts,
            dayKey = keyFmt.format(cal.time),
            label = label,
            shortLabel = shortLabel,
            daysAgo = daysAgo,
            hasExistingReport = hasReport
        )
    }
}

internal fun computeOutletReportPeriodSummary(
    period: String,
    reports: List<DailyReport>,
    expensesByReportId: Map<String, List<DailyReportExpense>>,
    damagedByReportId: Map<String, List<DailyReportDamagedMaterial>>,
    materialMap: Map<String, Material>,
    reference: Timestamp = Timestamp.now(),
    customStartMillis: Long? = null,
    customEndMillis: Long? = null,
    zoneId: ZoneId = ZoneId.systemDefault()
): OutletReportPeriodSummaryUi {
    val idLocale = Locale.forLanguageTag("id-ID")
    val shortDateFmt = DateTimeFormatter.ofPattern("dd MMM", idLocale)
    val fullDateFmt = DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale)
    val dayShortFmt = DateTimeFormatter.ofPattern("EEE", idLocale)
    val dayMonthNumFmt = DateTimeFormatter.ofPattern("dd/MM", idLocale)
    val shortMonthFmt = DateTimeFormatter.ofPattern("MMM", idLocale)

    val todayDate = Instant.ofEpochMilli(reference.toDate().time).atZone(zoneId).toLocalDate()
    val isCustomRange = period.equals("Custom", ignoreCase = true) && customStartMillis != null

    val periodLabel: String
    val startDate: LocalDate
    val endDate: LocalDate
    if (isCustomRange) {
        val rawStart = Instant.ofEpochMilli(customStartMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val rawEnd = Instant.ofEpochMilli(customEndMillis ?: customStartMillis).atZone(ZoneOffset.UTC).toLocalDate()
        if (rawStart.isAfter(rawEnd)) {
            startDate = rawEnd
            endDate = rawStart
        } else {
            startDate = rawStart
            endDate = rawEnd
        }
        val days = (ChronoUnit.DAYS.between(startDate, endDate) + 1L).coerceAtLeast(1L)
        periodLabel = if (days == 1L) "1 hari" else "$days hari"
    } else {
        endDate = todayDate
        when {
            period.equals("7 Hari", ignoreCase = true) -> {
                periodLabel = "7 hari"
                startDate = todayDate.minusDays(6L)
            }
            period.equals("3 Bulan", ignoreCase = true) -> {
                periodLabel = "3 bulan"
                startDate = todayDate.minusDays(89L)
            }
            period.equals("6 Bulan", ignoreCase = true) -> {
                periodLabel = "6 bulan"
                startDate = todayDate.minusMonths(6L).plusDays(1L)
            }
            period.equals("1 Tahun", ignoreCase = true) -> {
                periodLabel = "1 tahun"
                startDate = todayDate.minusYears(1L).plusDays(1L)
            }
            else -> {
                periodLabel = "30 hari"
                startDate = todayDate.minusDays(29L)
            }
        }
    }

    val spanDays = (ChronoUnit.DAYS.between(startDate, endDate) + 1L).coerceAtLeast(1L)
    val prevEndDate = startDate.minusDays(1L)
    val prevStartDate = prevEndDate.minusDays(spanDays - 1L)

    val reportsWithDate = reports.map { rep ->
        rep to Instant.ofEpochMilli(rep.date.toDate().time).atZone(zoneId).toLocalDate()
    }
    val currentPairs = reportsWithDate.filter { (_, d) -> !d.isBefore(startDate) && !d.isAfter(endDate) }
    val prevPairs = reportsWithDate.filter { (_, d) -> !d.isBefore(prevStartDate) && !d.isAfter(prevEndDate) }
    val currentReports = currentPairs.map { it.first }
    val prevReports = prevPairs.map { it.first }

    val totalSales = currentReports.sumOf { it.totalRevenue }
    val cashSales = currentReports.sumOf { it.cashRevenue }
    val qrisSales = currentReports.sumOf { it.qrisRevenue }
    val totalSold = currentReports.sumOf { it.totalSold }

    val currentExpenses = currentReports.flatMap { expensesByReportId[it.id].orEmpty() }
    val gasExp = currentExpenses.filter { it.category == ExpenseCategory.GAS }.sumOf { it.amount }
    val plasticExp = currentExpenses.filter { it.category == ExpenseCategory.PLASTIC_BAG }.sumOf { it.amount }
    val otherExp = currentExpenses.filter { it.category == ExpenseCategory.OTHER }.sumOf { it.amount }
    val totalExp = gasExp + plasticExp + otherExp
    val netRevenue = (totalSales - totalExp).coerceAtLeast(0L)

    val prevNet = prevReports.sumOf { rep ->
        val exp = expensesByReportId[rep.id].orEmpty().sumOf { it.amount }
        (rep.totalRevenue - exp).coerceAtLeast(0L)
    }
    val deltaPct = if (prevNet > 0L) {
        ((netRevenue - prevNet).toDouble() / prevNet.toDouble()) * 100.0
    } else {
        0.0
    }
    val isPositiveDelta = deltaPct >= 0.0
    val deltaText = if (prevNet > 0L) {
        val sign = if (deltaPct >= 0.0) "+" else ""
        "${String.format(idLocale, "%s%.1f%%", sign, deltaPct)} dibanding periode lalu"
    } else {
        "${currentReports.size} laporan tercatat pada periode ini"
    }

    val costPct = if (totalSales > 0L) {
        ((totalExp.toDouble() / totalSales.toDouble()) * 100.0)
    } else {
        0.0
    }

    val dateRangeText = when {
        startDate == endDate -> startDate.format(fullDateFmt)
        startDate.year == endDate.year -> "${startDate.format(shortDateFmt)} – ${endDate.format(fullDateFmt)}"
        else -> "${startDate.format(fullDateFmt)} – ${endDate.format(fullDateFmt)}"
    }

    val revenueByDate = currentPairs
        .groupBy { it.second }
        .mapValues { (_, list) -> list.sumOf { it.first.totalRevenue } }

    fun monthlyRevenues(monthCount: Int): List<Pair<String, Long>> {
        val endYm = YearMonth.from(endDate)
        val firstYm = endYm.minusMonths((monthCount - 1).toLong())
        return (0 until monthCount).map { offset ->
            val ym = firstYm.plusMonths(offset.toLong())
            val mStart = ym.atDay(1)
            val mEnd = ym.atEndOfMonth()
            val rev = currentPairs
                .filter { (_, d) -> !d.isBefore(mStart) && !d.isAfter(mEnd) }
                .sumOf { it.first.totalRevenue }
            ym.atDay(1).format(shortMonthFmt) to rev
        }
    }

    val rawBuckets: List<Pair<String, Long>> = when {
        !isCustomRange && period.equals("7 Hari", ignoreCase = true) -> (0L until 7L).map { offset ->
            val d = startDate.plusDays(offset)
            d.format(dayShortFmt).take(3) to (revenueByDate[d] ?: 0L)
        }
        !isCustomRange && period.equals("3 Bulan", ignoreCase = true) -> monthlyRevenues(3)
        !isCustomRange && period.equals("6 Bulan", ignoreCase = true) -> monthlyRevenues(6)
        !isCustomRange && period.equals("1 Tahun", ignoreCase = true) -> monthlyRevenues(12)
        !isCustomRange -> (0 until 6).map { idx ->
            val bStart = startDate.plusDays(idx * 5L)
            val bEnd = if (idx == 5) endDate else bStart.plusDays(4L)
            val rev = currentPairs
                .filter { (_, d) -> !d.isBefore(bStart) && !d.isAfter(bEnd) }
                .sumOf { it.first.totalRevenue }
            bStart.format(dayMonthNumFmt) to rev
        }
        spanDays <= 14L -> (0L until spanDays).map { offset ->
            val d = startDate.plusDays(offset)
            val lbl = if (spanDays <= 7L) d.format(dayShortFmt).take(3) else d.format(dayMonthNumFmt)
            lbl to (revenueByDate[d] ?: 0L)
        }
        spanDays <= 60L -> {
            val bucketCount = if (spanDays <= 35L) 6 else 8
            val step = (spanDays + bucketCount - 1L) / bucketCount
            val list = mutableListOf<Pair<String, Long>>()
            var cursor = startDate
            while (!cursor.isAfter(endDate)) {
                val bEnd = minOf(cursor.plusDays(step - 1L), endDate)
                val rev = currentPairs
                    .filter { (_, d) -> !d.isBefore(cursor) && !d.isAfter(bEnd) }
                    .sumOf { it.first.totalRevenue }
                list += cursor.format(dayMonthNumFmt) to rev
                cursor = bEnd.plusDays(1L)
            }
            list
        }
        spanDays <= 400L -> {
            val months = mutableListOf<YearMonth>()
            var ym = YearMonth.from(startDate)
            val endYm = YearMonth.from(endDate)
            while (!ym.isAfter(endYm)) {
                months += ym
                ym = ym.plusMonths(1)
            }
            months.map { curYm ->
                val mStart = maxOf(curYm.atDay(1), startDate)
                val mEnd = minOf(curYm.atEndOfMonth(), endDate)
                val rev = currentPairs
                    .filter { (_, d) -> !d.isBefore(mStart) && !d.isAfter(mEnd) }
                    .sumOf { it.first.totalRevenue }
                curYm.atDay(1).format(shortMonthFmt) to rev
            }
        }
        else -> {
            val list = mutableListOf<Pair<String, Long>>()
            var qStart = LocalDate.of(startDate.year, ((startDate.monthValue - 1) / 3) * 3 + 1, 1)
            while (!qStart.isAfter(endDate)) {
                val qEnd = qStart.plusMonths(3).minusDays(1)
                val clampedStart = maxOf(qStart, startDate)
                val clampedEnd = minOf(qEnd, endDate)
                val rev = currentPairs
                    .filter { (_, d) -> !d.isBefore(clampedStart) && !d.isAfter(clampedEnd) }
                    .sumOf { it.first.totalRevenue }
                val quarter = ((qStart.monthValue - 1) / 3) + 1
                val shortYr = qStart.year % 100
                list += "Q$quarter '${String.format(Locale.US, "%02d", shortYr)}" to rev
                qStart = qStart.plusMonths(3)
            }
            list
        }
    }

    val maxRev = rawBuckets.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    val trendBars = rawBuckets.map { (lbl, rev) ->
        val fraction = if (rev <= 0L) 0.08f else (rev.toFloat() / maxRev.toFloat()).coerceIn(0.15f, 1f)
        lbl to fraction
    }

    val currentDamaged = currentReports.flatMap { damagedByReportId[it.id].orEmpty() }
    val damagedSummary = currentDamaged
        .groupBy { it.materialId }
        .map { (matId, list) ->
            val mat = materialMap[matId]
            val unit = mat?.unit?.firestoreValue ?: "pcs"
            DamagedSummaryItemUi(
                materialId = matId,
                name = mat?.name ?: matId,
                quantityText = "${list.sumOf { it.quantity }} $unit"
            )
        }

    return OutletReportPeriodSummaryUi(
        periodLabel = periodLabel,
        dateRangeText = dateRangeText,
        reportCount = currentReports.size,
        netRevenueText = formatRupiah(netRevenue),
        deltaText = deltaText,
        isPositiveDelta = isPositiveDelta,
        totalSalesValueText = formatShortRupiah(totalSales),
        totalProductsSoldText = "${formatDecimal(totalSold)} pcs terjual",
        cashSalesText = formatRupiah(cashSales),
        qrisSalesText = formatRupiah(qrisSales),
        gasExpenseText = formatRupiah(gasExp),
        plasticExpenseText = formatRupiah(plasticExp),
        otherExpenseText = formatRupiah(otherExp),
        operationalCostValueText = formatShortRupiah(totalExp),
        operationalCostPercentText = "${String.format(idLocale, "%.1f%%", costPct)} dari omzet",
        estimatedProfitValueText = formatShortRupiah(netRevenue),
        trendBars = trendBars,
        damagedItems = damagedSummary
    )
}

internal fun computeOutletDashboardMetrics(
    assignedOutlet: Outlet?,
    todayReport: DailyReport?,
    recentReports: List<DailyReport>,
    distributions: List<OutletDistributionUi>,
    nowDate: Date = Date()
): OutletDashboardMetrics {
    val idLocale = Locale.forLanguageTag("id-ID")
    val headerDateFmt = SimpleDateFormat("EEEE, dd MMM yyyy", idLocale)
    val shortDateFmt = SimpleDateFormat("dd MMM", idLocale)
    val hourFmt = SimpleDateFormat("HH.mm", idLocale)

    val dailyTarget = (assignedOutlet?.dailyTarget ?: 2_000_000L).coerceAtLeast(1L)
    val todayRev = todayReport?.totalRevenue ?: 0L
    val targetProgress = (todayRev.toFloat() / dailyTarget.toFloat()).coerceIn(0f, 1f)
    val targetPercent = (targetProgress * 100f).toInt().coerceIn(0, 100)

    val previousReport = if (todayReport != null) {
        recentReports.firstOrNull { it.id != todayReport.id }
    } else {
        recentReports.firstOrNull()
    }

    val pendingConfirmCount = distributions.count {
        it.status == DistributionStatus.SENT || it.status == DistributionStatus.ARRIVED
    }
    val arrivedPendingCount = distributions.count { it.status == DistributionStatus.ARRIVED }
    val pendingRequestCount = distributions.count { it.status == DistributionStatus.DRAFT }

    val todayDists = distributions.filter { it.isToday }
    val todayReceivedUnits = todayDists.sumOf { dist ->
        when (dist.status) {
            DistributionStatus.RECEIVED,
            DistributionStatus.PARTIALLY_RECEIVED -> dist.totalReceived ?: dist.totalSent
            DistributionStatus.SENT,
            DistributionStatus.ARRIVED -> dist.totalSent
            else -> 0
        }
    }

    val todayRoutine = todayDists.firstOrNull { it.type == DistributionType.ROUTINE }
    val morningRoutineStatusLabel = when (todayRoutine?.status) {
        DistributionStatus.RECEIVED -> "Rutin pagi diterima"
        DistributionStatus.PARTIALLY_RECEIVED -> "Rutin diterima sebagian"
        DistributionStatus.ARRIVED -> "Rutin sudah tiba di outlet"
        DistributionStatus.SENT -> "Rutin menunggu konfirmasi"
        DistributionStatus.NOT_RECEIVED -> "Rutin tidak diterima"
        else -> "Rutin belum dikirim"
    }

    return OutletDashboardMetrics(
        todayDateLabel = headerDateFmt.format(nowDate),
        hasTodayReport = todayReport != null,
        todayReportTimeLabel = todayReport?.let { hourFmt.format(it.date.toDate()) },
        todayRevenue = todayRev,
        todayCashRevenue = todayReport?.cashRevenue ?: 0L,
        todayQrisRevenue = todayReport?.qrisRevenue ?: 0L,
        todaySoldPieces = todayReport?.totalSold ?: 0,
        dailyTarget = dailyTarget,
        targetProgress = targetProgress,
        targetPercent = targetPercent,
        lastReportDateLabel = previousReport?.let { shortDateFmt.format(it.date.toDate()) },
        lastReportRevenue = previousReport?.totalRevenue ?: (assignedOutlet?.totalRevenue ?: 0L),
        lastReportSold = previousReport?.totalSold ?: (assignedOutlet?.totalPiecesSold ?: 0),
        pendingConfirmCount = pendingConfirmCount,
        arrivedPendingCount = arrivedPendingCount,
        pendingRequestCount = pendingRequestCount,
        todayReceivedUnits = todayReceivedUnits,
        morningRoutineStatusLabel = morningRoutineStatusLabel
    )
}

internal fun recomputeOutletState(
    raw: OutletUiState,
    currentUserEmail: String?
): OutletUiState {
    val matchedUser = raw.rawUsers.firstOrNull {
        !currentUserEmail.isNullOrBlank() && it.email.equals(currentUserEmail, ignoreCase = true)
    }
    val assignedOutlet = matchedUser?.outletId?.let { oid ->
        raw.rawOutlets.firstOrNull { it.id == oid }
    } ?: raw.rawOutlets.firstOrNull { it.isActive } ?: raw.rawOutlets.firstOrNull()

    val matMap = raw.rawMaterials.associateBy { it.id }
    val userMap = raw.rawUsers.associateBy { it.id }
    val idLocale = Locale.forLanguageTag("id-ID")
    val timeFmt = SimpleDateFormat("dd MMM, HH.mm", idLocale)
    val hourFmt = SimpleDateFormat("HH.mm", idLocale)
    val nowTs = Timestamp.now()

    val outletDists = raw.rawDistributions
        .filter { assignedOutlet == null || it.outletId == assignedOutlet.id }
        .sortedByDescending { it.createdAt.seconds }
        .map { dist ->
            val items = dist.items.map { item ->
                val mat = matMap[item.materialId]
                OutletDistributionItemUi(
                    id = item.id,
                    materialId = item.materialId,
                    materialName = mat?.name ?: item.materialId,
                    unitLabel = mat?.unit?.firestoreValue ?: "pcs",
                    quantitySent = item.quantitySent,
                    quantityReceived = item.quantityReceived,
                    note = item.note
                )
            }
            val isToday = isSameCalendarDay(dist.createdAt, nowTs)
            val createdDate = Date(dist.createdAt.toDate().time)
            val createdByName = userMap[dist.createdBy]?.name?.takeIf { it.isNotBlank() }
                ?: dist.createdBy.ifBlank { "Gudang" }
            val confirmedByName = dist.confirmedBy?.let { cid ->
                if (cid.equals("system", ignoreCase = true)) {
                    "Sistem"
                } else {
                    userMap[cid]?.name?.takeIf { it.isNotBlank() } ?: cid
                }
            }
            val totalReceived = if (items.any { it.quantityReceived != null }) {
                items.sumOf { it.quantityReceived ?: 0 }
            } else {
                null
            }
            OutletDistributionUi(
                id = dist.id,
                status = dist.status,
                type = dist.type,
                deliveryMethod = dist.deliveryMethod,
                timeLabel = if (isToday) "Hari ini, ${hourFmt.format(createdDate)}" else timeFmt.format(createdDate),
                isToday = isToday,
                createdAtMillis = dist.createdAt.toDate().time,
                createdByName = createdByName,
                confirmedByName = confirmedByName,
                sentTimeLabel = dist.sentAt?.let { timeFmt.format(it.toDate()) },
                arrivedTimeLabel = dist.arrivedAt?.let { timeFmt.format(it.toDate()) },
                confirmedTimeLabel = dist.confirmedAt?.let { timeFmt.format(it.toDate()) },
                note = dist.note,
                confirmationNote = dist.confirmationNote,
                receiptPhotoUrl = dist.receiptPhotoUrl,
                items = items,
                totalSent = items.sumOf { it.quantitySent },
                totalReceived = totalReceived
            )
        }

    val outletReports = raw.rawReports
        .filter { assignedOutlet == null || it.outletId == assignedOutlet.id }
        .sortedByDescending { it.date.seconds }
    val todayReport = outletReports.firstOrNull { isSameCalendarDay(it.date, nowTs) }

    val prodMap = raw.rawProducts.associateBy { it.id }
    val productsByReportId = raw.rawReportProducts.groupBy { it.dailyReportId }
    val expensesByReportId = raw.rawReportExpenses.groupBy { it.dailyReportId.orEmpty() }
    val damagedByReportId = raw.rawReportDamaged.groupBy { it.dailyReportId }
    val fallbackOutletStaffName = raw.rawUsers
        .firstOrNull { it.role == Role.OUTLET && assignedOutlet != null && it.outletId == assignedOutlet.id }
        ?.name
        ?.replace(Regex("\\s*\\(.*\\)"), "")
        ?.takeIf { it.isNotBlank() }
        ?: matchedUser?.name?.replace(Regex("\\s*\\(.*\\)"), "")?.takeIf { it.isNotBlank() }
        ?: "Dimas Pratama"

    val reportDateFmt = SimpleDateFormat("EEE, dd MMM yyyy", idLocale)
    val dayMonthYearFmt = SimpleDateFormat("dd MMM yyyy", idLocale)
    val fullDateFmt = SimpleDateFormat("EEEE, dd MMMM yyyy", idLocale)

    val historyItems = outletReports.map { rep ->
        val dateObj = rep.date.toDate()
        val daysAgo = calendarDaysBetween(rep.date, nowTs)
        val senderName = if (rep.createdBy.isNotBlank()) {
            userMap[rep.createdBy]?.name
                ?.replace(Regex("\\s*\\(.*\\)"), "")
                ?.takeIf { it.isNotBlank() }
                ?: rep.createdBy
        } else {
            fallbackOutletStaffName
        }
        val repProducts = productsByReportId[rep.id].orEmpty().map { rp ->
            ReportProductLineUi(
                id = rp.id,
                productName = prodMap[rp.productId]?.name ?: rp.productId,
                quantity = rp.quantity,
                price = rp.price,
                subtotal = rp.subtotal
            )
        }
        val repExpenses = expensesByReportId[rep.id].orEmpty().map { exp ->
            val catLabel = when (exp.category) {
                ExpenseCategory.GAS -> "Gas & bahan bakar"
                ExpenseCategory.PLASTIC_BAG -> "Plastik & tusuk"
                ExpenseCategory.OTHER -> "Lainnya"
            }
            ReportExpenseLineUi(
                id = exp.id,
                categoryLabel = catLabel,
                amount = exp.amount,
                note = exp.note
            )
        }
        val repDamaged = damagedByReportId[rep.id].orEmpty().map { dmg ->
            val mat = matMap[dmg.materialId]
            val unit = mat?.unit?.firestoreValue ?: "pcs"
            ReportDamagedLineUi(
                id = dmg.id,
                materialName = mat?.name ?: dmg.materialId,
                quantityText = "${dmg.quantity} $unit",
                note = dmg.note
            )
        }
        val totalExp = repExpenses.sumOf { it.amount }
        val dmgCount = damagedByReportId[rep.id].orEmpty().sumOf { it.quantity }
        val dateTitle = when (daysAgo) {
            0 -> "Hari ini, ${dayMonthYearFmt.format(dateObj)}"
            1 -> "Kemarin, ${dayMonthYearFmt.format(dateObj)}"
            else -> reportDateFmt.format(dateObj)
        }

        OutletReportHistoryItemUi(
            id = rep.id,
            date = rep.date,
            dateMillis = dateObj.time,
            dateLabel = dateTitle,
            fullDateLabel = fullDateFmt.format(dateObj),
            timeLabel = "${hourFmt.format(dateObj)} WIB",
            daysAgo = daysAgo,
            createdById = rep.createdBy,
            createdByName = senderName,
            createdByInitials = buildInitials(senderName),
            cashRevenue = rep.cashRevenue,
            qrisRevenue = rep.qrisRevenue,
            totalRevenue = rep.totalRevenue,
            totalSold = rep.totalSold,
            totalExpense = totalExp,
            damagedCount = dmgCount,
            netDeposit = (rep.totalRevenue - totalExp).coerceAtLeast(0L),
            isEditable = isReportEditable(rep.date, nowTs, rep.reviewStatus),
            reviewStatus = rep.reviewStatus,
            reviewNote = rep.reviewNote,
            reviewedAtLabel = rep.reviewedAt?.let { timeFmt.format(it.toDate()) },
            productLines = repProducts,
            expenseLines = repExpenses,
            damagedLines = repDamaged
        )
    }

    val rejectedItems = historyItems.filter { it.reviewStatus == ReportReviewStatus.REJECTED }
    val dateCandidates = buildReportDateCandidates(outletReports, nowTs)
    val periodSummary = computeOutletReportPeriodSummary(
        period = raw.selectedReportPeriod,
        reports = outletReports,
        expensesByReportId = expensesByReportId,
        damagedByReportId = damagedByReportId,
        materialMap = matMap,
        reference = nowTs,
        customStartMillis = raw.customReportStartMillis,
        customEndMillis = raw.customReportEndMillis
    )
    val dashboardMetrics = computeOutletDashboardMetrics(
        assignedOutlet = assignedOutlet,
        todayReport = todayReport,
        recentReports = outletReports,
        distributions = outletDists,
        nowDate = nowTs.toDate()
    )

    val arrivedDists = outletDists.filter { it.status == DistributionStatus.ARRIVED }
    return raw.copy(
        staffName = matchedUser?.name?.takeIf { it.isNotBlank() } ?: "Dimas Pratama",
        assignedOutlet = assignedOutlet,
        activeMaterials = raw.rawMaterials.filter { it.isActive },
        activeProducts = raw.rawProducts.filter { it.isActive },
        distributions = outletDists,
        arrivedDistributions = arrivedDists,
        recentReports = outletReports,
        reportHistoryItems = historyItems,
        rejectedReports = rejectedItems,
        reportDateCandidates = dateCandidates,
        reportPeriodSummary = periodSummary,
        todayReport = todayReport,
        dashboardMetrics = dashboardMetrics
    )
}
