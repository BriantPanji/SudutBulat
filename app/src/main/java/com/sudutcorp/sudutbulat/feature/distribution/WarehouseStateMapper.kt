package com.sudutcorp.sudutbulat.feature.distribution

import com.sudutcorp.sudutbulat.core.util.buildInitials
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun recomputeWarehouseState(
    raw: WarehouseUiState,
    currentEmail: String?
): WarehouseUiState {
    val activeOutlets = raw.outlets.filter { it.isActive }
    val activeMaterials = raw.materials.filter { it.isActive }
    val outletMap = raw.outlets.associateBy { it.id }
    val materialMap = raw.materials.associateBy { it.id }
    val userMap = raw.users.associateBy { it.id }

    val startOfTodaySec = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis / 1000L

    val idLocale = Locale.forLanguageTag("id-ID")
    val dateTimeFmt = SimpleDateFormat("dd MMM, HH.mm", idLocale)
    val clockFmt = SimpleDateFormat("HH.mm", idLocale)
    val todayDateLabel = SimpleDateFormat("EEEE, dd MMM yyyy", idLocale).format(Date())

    val matchedUser = raw.users.firstOrNull {
        !currentEmail.isNullOrBlank() && it.email.equals(currentEmail, ignoreCase = true)
    }
    val adminName = matchedUser?.name?.takeIf { it.isNotBlank() } ?: "Admin Gudang"
    val adminInitials = matchedUser?.name?.takeIf { it.isNotBlank() }?.let(::buildInitials) ?: "GD"

    val cards = raw.distributions.map { dist ->
        val detailItems = dist.items.map { item ->
            val mat = materialMap[item.materialId]
            DistributionItemDetailUi(
                id = item.id,
                materialId = item.materialId,
                materialName = mat?.name ?: item.materialId,
                unitLabel = mat?.unit?.firestoreValue ?: "pcs",
                quantitySent = item.quantitySent,
                quantityReceived = item.quantityReceived,
                note = item.note
            )
        }
        val totalQty = detailItems.sumOf { it.quantitySent }
        val summary = detailItems.take(2).joinToString(", ") { item ->
            "${item.materialName} (${item.quantitySent} ${item.unitLabel})"
        }.let { base ->
            if (detailItems.size > 2) "$base +${detailItems.size - 2} lainnya" else base
        }.ifBlank { "Belum ada rincian item" }

        val outlet = outletMap[dist.outletId]
        val outletName = outlet?.let {
            if (it.name.startsWith("Outlet", ignoreCase = true)) it.name else "Outlet ${it.name}"
        } ?: dist.outletId

        val createdDate = dist.createdAt.toDate()

        DistributionCardUi(
            id = dist.id,
            outletId = dist.outletId,
            outletName = outletName,
            createdByName = userMap[dist.createdBy]?.name ?: dist.createdBy,
            confirmedByName = dist.confirmedBy?.let { userMap[it]?.name ?: it },
            status = dist.status,
            type = dist.type,
            deliveryMethod = dist.deliveryMethod,
            totalQuantity = totalQty,
            itemsSummary = summary,
            items = detailItems,
            timeLabel = dateTimeFmt.format(createdDate),
            todayTimeLabel = clockFmt.format(createdDate),
            sentTimeLabel = dist.sentAt?.toDate()?.let { dateTimeFmt.format(it) },
            arrivedTimeLabel = dist.arrivedAt?.toDate()?.let { dateTimeFmt.format(it) },
            confirmedTimeLabel = dist.confirmedAt?.toDate()?.let { dateTimeFmt.format(it) },
            createdAtMillis = createdDate.time,
            note = dist.note,
            confirmationNote = dist.confirmationNote,
            receiptPhotoUrl = dist.receiptPhotoUrl,
            isToday = dist.createdAt.seconds >= startOfTodaySec
        )
    }

    // Only today's active ROUTINE distributions count toward daily routine completion.
    val outletsWithTodayRoutine = raw.distributions
        .filter {
            it.type == DistributionType.ROUTINE &&
                it.createdAt.seconds >= startOfTodaySec &&
                it.status != DistributionStatus.DRAFT &&
                it.status != DistributionStatus.CANCELLED
        }
        .map { it.outletId }
        .toSet()

    val pendingMorning = activeOutlets.filter { it.id !in outletsWithTodayRoutine }
    val completedMorningCount = activeOutlets.size - pendingMorning.size
    val pendingRequests = cards.filter { it.isToday && it.status == DistributionStatus.DRAFT }
    val todayPendingAdditionalCount = cards.count {
        it.isToday && it.type == DistributionType.ADDITIONAL && it.status == DistributionStatus.DRAFT
    }
    val todayIssueCards = cards
        .filter {
            it.isToday && (
                it.status == DistributionStatus.PARTIALLY_RECEIVED ||
                    it.status == DistributionStatus.NOT_RECEIVED
                )
        }
        .sortedByDescending { it.createdAtMillis }
    val todayRecentCards = cards
        .filter { it.isToday && it.status != DistributionStatus.DRAFT }
        .sortedByDescending { it.createdAtMillis }
        .take(4)
    val activeMaterialIds = activeMaterials.map { it.id }.toSet()
    val dashboardMetrics = computeWarehouseDashboardMetrics(
        activeOutlets = activeOutlets,
        activeMaterialIds = activeMaterialIds,
        cards = cards,
        completedMorningCount = completedMorningCount
    )

    return raw.copy(
        adminName = adminName,
        adminInitials = adminInitials,
        todayDateLabel = todayDateLabel,
        activeOutlets = activeOutlets,
        activeMaterials = activeMaterials,
        outletsPendingMorning = pendingMorning,
        outletsCompletedMorningCount = completedMorningCount,
        pendingRequests = pendingRequests,
        todayPendingAdditionalCount = todayPendingAdditionalCount,
        todayIssueCards = todayIssueCards,
        todayRecentCards = todayRecentCards,
        dashboardMetrics = dashboardMetrics,
        distributionCards = cards
    )
}
