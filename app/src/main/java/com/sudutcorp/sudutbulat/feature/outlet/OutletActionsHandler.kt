package com.sudutcorp.sudutbulat.feature.outlet

import com.google.firebase.Timestamp
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.formatRupiah
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.DailyReport
import com.sudutcorp.sudutbulat.data.model.DailyReportDamagedMaterial
import com.sudutcorp.sudutbulat.data.model.DailyReportExpense
import com.sudutcorp.sudutbulat.data.model.DailyReportProduct
import com.sudutcorp.sudutbulat.data.model.DistributionStatus
import com.sudutcorp.sudutbulat.data.model.DistributionType
import com.sudutcorp.sudutbulat.data.model.ExpenseCategory
import com.sudutcorp.sudutbulat.data.model.MaterialDistribution
import com.sudutcorp.sudutbulat.data.model.MaterialDistributionItem
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.remote.MAX_REPORT_CREATE_DAYS_BACK
import com.sudutcorp.sudutbulat.data.remote.MAX_REPORT_EDIT_DAYS_BACK
import com.sudutcorp.sudutbulat.data.remote.calendarDaysBetween
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.MaterialDistributionRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal class OutletActionsHandler(
    private val outletRepository: OutletRepository,
    private val distributionRepository: MaterialDistributionRepository,
    private val dailyReportRepository: DailyReportRepository,
    private val authRepository: AuthRepository,
    private val mediaUploader: CloudinaryMediaUploader,
    private val notificationRepository: NotificationRepository?,
    private val state: MutableStateFlow<OutletUiState>,
    private val effects: Channel<OutletUiEffect>,
    private val onReportError: (source: String, error: Throwable) -> Unit
) {
    private fun resolveCurrentUser(): User? {
        val email = authRepository.getCurrentUserEmail()
        return state.value.rawUsers.firstOrNull {
            !email.isNullOrBlank() && it.email.equals(email, ignoreCase = true)
        }
    }

    private fun assignedOutletDisplayName(outlet: Outlet? = state.value.assignedOutlet): String {
        val raw = outlet?.name?.takeIf { it.isNotBlank() } ?: return "Outlet"
        return if (raw.startsWith("Outlet", ignoreCase = true)) raw else "Outlet $raw"
    }

    suspend fun toggleAssignedOutletOpen() {
        val outlet = state.value.assignedOutlet ?: return
        val nextOpen = !outlet.isOpen
        val displayName = assignedOutletDisplayName(outlet)
        state.update { it.copy(isActionLoading = true) }
        outletRepository.setOutletOpen(outlet.id, nextOpen)
            .onSuccess {
                state.update { it.copy(isActionLoading = false) }
                val label = if (nextOpen) "Buka" else "Tutup"
                notificationRepository?.createNotification(
                    AppNotification(
                        title = "$displayName sekarang $label",
                        description = "Staf ${state.value.staffName} mengubah status operasional $displayName menjadi $label.",
                        type = NotificationType.OUTLET_STATUS_CHANGED,
                        recipientRole = Role.OWNER,
                        targetOutletId = outlet.id
                    )
                )
                effects.send(OutletUiEffect.ShowSnackbar("Status $displayName diubah ke $label."))
            }
            .onFailure { e -> onReportError("mengubah status outlet", e) }
    }

    suspend fun updateAssignedOutletPhoto(jpegBytes: ByteArray) {
        val outlet = state.value.assignedOutlet
        if (outlet == null || !outlet.isActive) {
            effects.send(OutletUiEffect.ShowSnackbar("Outlet tidak ditemukan atau nonaktif."))
            return
        }
        if (jpegBytes.isEmpty()) return

        val displayName = assignedOutletDisplayName(outlet)
        state.update { it.copy(isUpdatingOutletPhoto = true) }

        val uploadResult = mediaUploader.uploadOutletPhoto(outletId = outlet.id, jpegBytes = jpegBytes)
        if (uploadResult.isFailure) {
            state.update { it.copy(isUpdatingOutletPhoto = false) }
            onReportError("mengunggah foto outlet", uploadResult.exceptionOrNull() ?: IllegalStateException("Upload gagal."))
            return
        }

        val uploadedUrl = uploadResult.getOrThrow()
        ProfileImageProcessor.cacheJpegForUrl(uploadedUrl, jpegBytes)

        outletRepository.updateOutletPhoto(outlet.id, uploadedUrl)
            .onSuccess {
                state.update { current ->
                    val updatedOutlets = current.rawOutlets.map {
                        if (it.id == outlet.id) it.copy(photoUrl = uploadedUrl) else it
                    }
                    recomputeOutletState(
                        current.copy(rawOutlets = updatedOutlets, isUpdatingOutletPhoto = false),
                        authRepository.getCurrentUserEmail()
                    )
                }
                effects.send(OutletUiEffect.ShowSnackbar("Foto profil $displayName berhasil diperbarui."))
            }
            .onFailure { e ->
                state.update { it.copy(isUpdatingOutletPhoto = false) }
                onReportError("menyimpan foto outlet", e)
            }
    }

    suspend fun removeAssignedOutletPhoto() {
        val outlet = state.value.assignedOutlet
        if (outlet == null || !outlet.isActive) {
            effects.send(OutletUiEffect.ShowSnackbar("Outlet tidak ditemukan atau nonaktif."))
            return
        }

        val displayName = assignedOutletDisplayName(outlet)
        state.update { it.copy(isUpdatingOutletPhoto = true) }

        outletRepository.updateOutletPhoto(outlet.id, null)
            .onSuccess {
                state.update { current ->
                    val updatedOutlets = current.rawOutlets.map {
                        if (it.id == outlet.id) it.copy(photoUrl = null) else it
                    }
                    recomputeOutletState(
                        current.copy(rawOutlets = updatedOutlets, isUpdatingOutletPhoto = false),
                        authRepository.getCurrentUserEmail()
                    )
                }
                effects.send(OutletUiEffect.ShowSnackbar("Foto profil $displayName dihapus."))
            }
            .onFailure { e ->
                state.update { it.copy(isUpdatingOutletPhoto = false) }
                onReportError("menghapus foto outlet", e)
            }
    }

    suspend fun confirmDistribution(
        distributionId: String,
        receivedByItemId: Map<String, Int>,
        note: String,
        receiptPhotoBytes: ByteArray?
    ) {
        val dist = state.value.distributions.firstOrNull { it.id == distributionId } ?: return
        val updatedItems = dist.items.map { item ->
            val rec = (receivedByItemId[item.id] ?: item.quantitySent).coerceAtLeast(0)
            MaterialDistributionItem(
                id = item.id,
                distributionId = distributionId,
                materialId = item.materialId,
                quantitySent = item.quantitySent,
                quantityReceived = rec,
                note = item.note
            )
        }
        val status = resolveConfirmationStatus(
            updatedItems.map { it.quantitySent to (it.quantityReceived ?: 0) }
        )
        val requiresPhoto = status != DistributionStatus.NOT_RECEIVED
        if (requiresPhoto && (receiptPhotoBytes == null || receiptPhotoBytes.isEmpty())) {
            effects.send(OutletUiEffect.ShowSnackbar("Wajib unggah foto bukti barang yang diterima."))
            return
        }

        state.update { it.copy(isActionLoading = true) }

        val uploadedPhotoUrl = if (requiresPhoto) {
            val photoBytes = receiptPhotoBytes!!
            val uploadResult = mediaUploader.uploadDistributionReceiptPhoto(
                distributionId = distributionId,
                jpegBytes = photoBytes
            )
            if (uploadResult.isFailure) {
                state.update { it.copy(isActionLoading = false) }
                val detail = uploadResult.exceptionOrNull()?.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Gagal mengunggah foto bukti ke Cloudinary."
                effects.send(OutletUiEffect.ShowSnackbar(detail))
                return
            }
            val secureUrl = uploadResult.getOrThrow()
            ProfileImageProcessor.cacheJpegForUrl(secureUrl, photoBytes)
            secureUrl
        } else {
            null
        }

        val confirmedBy = resolveCurrentUser()?.id ?: authRepository.getCurrentUserUid() ?: "staff"
        val cleanNote = note.trim().ifBlank { "Stok diterima dan dikonfirmasi staf outlet" }
        distributionRepository.confirmDistribution(
            distributionId = distributionId,
            confirmedBy = confirmedBy,
            confirmationNote = cleanNote,
            updatedItems = updatedItems,
            status = status,
            receiptPhotoUrl = uploadedPhotoUrl
        ).onSuccess {
            val outlet = state.value.assignedOutlet
            val outletName = assignedOutletDisplayName(outlet)
            val isIssue = status == DistributionStatus.PARTIALLY_RECEIVED || status == DistributionStatus.NOT_RECEIVED
            val totalRec = updatedItems.sumOf { it.quantityReceived ?: 0 }
            val totalSent = updatedItems.sumOf { it.quantitySent }
            if (isIssue) {
                val issueLabel = if (status == DistributionStatus.NOT_RECEIVED) "tidak diterima" else "diterima sebagian ($totalRec/$totalSent unit)"
                val desc = "Distribusi ${dist.type.label.lowercase()} di $outletName $issueLabel. Catatan: $cleanNote"
                notificationRepository?.createNotification(
                    AppNotification(
                        title = "Kendala distribusi — $outletName",
                        description = desc,
                        type = NotificationType.DISTRIBUTION_ISSUE,
                        recipientRole = Role.WAREHOUSE,
                        targetOutletId = outlet?.id,
                        targetDistributionId = distributionId
                    )
                )
            } else {
                notificationRepository?.createNotification(
                    AppNotification(
                        title = "Distribusi diterima — $outletName",
                        description = "$outletName mengonfirmasi distribusi ${dist.type.label.lowercase()} diterima lengkap ($totalRec unit).",
                        type = NotificationType.DISTRIBUTION_CONFIRMED,
                        recipientRole = Role.WAREHOUSE,
                        targetOutletId = outlet?.id,
                        targetDistributionId = distributionId
                    )
                )
            }
            state.update { it.copy(isActionLoading = false) }
            effects.send(OutletUiEffect.ShowSnackbar("Penerimaan stok berhasil dikonfirmasi."))
            effects.send(OutletUiEffect.DistributionConfirmed)
        }.onFailure { e ->
            onReportError("mengonfirmasi penerimaan stok", e)
        }
    }

    suspend fun cancelStockRequest(distributionId: String) {
        val dist = state.value.distributions.firstOrNull { it.id == distributionId } ?: return
        if (dist.status != DistributionStatus.DRAFT) return

        state.update { it.copy(isActionLoading = true) }
        val cancelledBy = resolveCurrentUser()?.id ?: authRepository.getCurrentUserUid() ?: "staff"
        distributionRepository.updateDistributionStatus(
            id = distributionId,
            status = DistributionStatus.CANCELLED,
            confirmedBy = cancelledBy,
            confirmationNote = "Dibatalkan oleh staf outlet",
            confirmedAt = Timestamp.now()
        ).onSuccess {
            val outlet = state.value.assignedOutlet
            val outletName = assignedOutletDisplayName(outlet)
            notificationRepository?.createNotification(
                AppNotification(
                    title = "Permintaan distribusi dibatalkan — $outletName",
                    description = "$outletName membatalkan permintaan distribusi tambahan (${dist.items.size} bahan, ${dist.totalSent} unit).",
                    type = NotificationType.DISTRIBUTION_REQUEST_CANCELLED,
                    recipientRole = Role.WAREHOUSE,
                    targetOutletId = outlet?.id,
                    targetDistributionId = distributionId
                )
            )
            state.update { it.copy(isActionLoading = false) }
            effects.send(OutletUiEffect.ShowSnackbar("Permintaan tambahan stok dibatalkan."))
            effects.send(OutletUiEffect.StockRequestCancelled)
        }.onFailure { e ->
            onReportError("membatalkan permintaan stok", e)
        }
    }

    suspend fun submitStockRequest() {
        val outlet = state.value.assignedOutlet
        val form = state.value.requestForm
        val items = form.itemQuantities.mapNotNull { (matId, qtyStr) ->
            val qty = qtyStr.toIntOrNull() ?: 0
            if (qty > 0) MaterialDistributionItem(materialId = matId, quantitySent = qty) else null
        }

        val error = when {
            outlet == null -> "Outlet penugasan belum ditemukan."
            items.isEmpty() -> "Masukkan jumlah minimal 1 bahan mentah (> 0)."
            else -> null
        }
        if (error != null) {
            state.update { it.copy(requestForm = form.copy(errorMessage = error)) }
            return
        }

        state.update { it.copy(requestForm = form.copy(isSaving = true, errorMessage = null)) }
        val createdBy = resolveCurrentUser()?.id ?: authRepository.getCurrentUserUid() ?: "staff"
        val distribution = MaterialDistribution(
            outletId = outlet!!.id,
            createdBy = createdBy,
            status = DistributionStatus.DRAFT,
            type = DistributionType.ADDITIONAL,
            note = form.note.trim().ifBlank { "Permintaan tambahan stok dari Outlet ${outlet.name}" },
            createdAt = Timestamp.now()
        )
        distributionRepository.createDistribution(distribution, items)
            .onSuccess { savedId ->
                val outletName = assignedOutletDisplayName(outlet)
                val totalQty = items.sumOf { it.quantitySent }
                notificationRepository?.createNotification(
                    AppNotification(
                        title = "Permintaan distribusi tambahan — $outletName",
                        description = "$outletName meminta tambahan ${items.size} bahan ($totalQty unit). ${form.note.trim()}".trim(),
                        type = NotificationType.DISTRIBUTION_REQUESTED,
                        recipientRole = Role.WAREHOUSE,
                        targetOutletId = outlet.id,
                        targetDistributionId = savedId
                    )
                )
                state.update {
                    it.copy(
                        showStockRequestSheet = false,
                        requestForm = StockRequestFormState()
                    )
                }
                effects.send(OutletUiEffect.ShowSnackbar("Permintaan tambahan stok berhasil dikirim ke Gudang."))
                effects.send(OutletUiEffect.StockRequestSaved)
            }
            .onFailure { e ->
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                val msg = "Gagal mengirim permintaan stok: $detail"
                state.update { it.copy(requestForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OutletUiEffect.ShowSnackbar(msg))
            }
    }

    suspend fun loadExistingReportForEdit(reportId: String) {
        val existingInMemory = state.value.recentReports.firstOrNull { it.id == reportId }
        if (existingInMemory != null && !isReportEditable(existingInMemory.date, Timestamp.now(), existingInMemory.reviewStatus)) {
            val msg = "Laporan lebih dari $MAX_REPORT_EDIT_DAYS_BACK hari terakhir terkunci dan tidak dapat diedit."
            state.update { it.copy(reportForm = it.reportForm.copy(errorMessage = msg)) }
            effects.send(OutletUiEffect.ShowSnackbar(msg))
            return
        }

        state.update {
            it.copy(
                reportForm = it.reportForm.copy(
                    isLoadingExisting = true,
                    pendingDuplicateReport = null,
                    errorMessage = null
                )
            )
        }
        dailyReportRepository.getFullDailyReport(reportId)
            .onSuccess { full ->
                if (full == null) {
                    state.update {
                        it.copy(
                            reportForm = it.reportForm.copy(
                                isLoadingExisting = false,
                                errorMessage = "Data laporan tidak ditemukan."
                            )
                        )
                    }
                    return@onSuccess
                }
                if (!isReportEditable(full.report.date, Timestamp.now(), full.report.reviewStatus)) {
                    val msg = "Laporan lebih dari $MAX_REPORT_EDIT_DAYS_BACK hari terakhir terkunci dan tidak dapat diedit."
                    state.update {
                        it.copy(
                            reportForm = it.reportForm.copy(
                                isLoadingExisting = false,
                                errorMessage = msg
                            )
                        )
                    }
                    effects.send(OutletUiEffect.ShowSnackbar(msg))
                    return@onSuccess
                }
                val matMap = state.value.rawMaterials.associateBy { it.id }
                state.update {
                    it.copy(
                        reportForm = DailyReportFormState(
                            isFormVisible = true,
                            editingReportId = full.report.id,
                            editingReportDate = full.report.date,
                            productQuantities = full.products
                                .filter { p -> p.quantity > 0 }
                                .associate { p -> p.productId to p.quantity.toString() },
                            cashRevenueInput = full.report.cashRevenue.toString(),
                            qrisRevenueInput = full.report.qrisRevenue.toString(),
                            expenses = full.expenses.mapIndexed { idx, exp ->
                                DraftExpenseEntry(
                                    id = exp.id.ifBlank { "exp_edit_$idx" },
                                    category = exp.category,
                                    amount = exp.amount,
                                    note = exp.note.orEmpty()
                                )
                            },
                            damagedMaterials = full.damagedMaterials.mapIndexed { idx, dmg ->
                                DraftDamagedEntry(
                                    id = dmg.id.ifBlank { "dmg_edit_$idx" },
                                    materialId = dmg.materialId,
                                    materialName = matMap[dmg.materialId]?.name ?: dmg.materialId,
                                    quantity = dmg.quantity,
                                    note = dmg.note.orEmpty()
                                )
                            }
                        )
                    )
                }
                effects.send(OutletUiEffect.ShowSnackbar("Data laporan dimuat. Silakan ubah lalu simpan pembaruan."))
            }
            .onFailure { e ->
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                state.update {
                    it.copy(
                        reportForm = it.reportForm.copy(
                            isLoadingExisting = false,
                            errorMessage = "Gagal memuat laporan: $detail"
                        )
                    )
                }
                effects.send(OutletUiEffect.ShowSnackbar("Gagal memuat laporan: $detail"))
            }
    }

    suspend fun submitDailyReport(overwriteReportId: String?) {
        val outlet = state.value.assignedOutlet
        val form = state.value.reportForm
        val productMap = state.value.rawProducts.associateBy { it.id }

        val soldProducts = form.productQuantities.mapNotNull { (prodId, qtyStr) ->
            val qty = qtyStr.toIntOrNull() ?: 0
            val prod = productMap[prodId]
            if (qty > 0 && prod != null) {
                DailyReportProduct(productId = prodId, quantity = qty, price = prod.price)
            } else null
        }
        val totalSold = soldProducts.sumOf { it.quantity }
        val autoRevenue = soldProducts.sumOf { it.subtotal }
        val cashRev = form.cashRevenueInput.toLongOrNull() ?: autoRevenue
        val qrisRev = form.qrisRevenueInput.toLongOrNull() ?: 0L
        val totalRev = cashRev + qrisRev

        val nowTs = Timestamp.now()
        val resolvedUpdateId = overwriteReportId ?: form.editingReportId
        val existingForDate = resolvedUpdateId?.let { id ->
            state.value.recentReports.firstOrNull { it.id == id }
                ?: form.pendingDuplicateReport?.takeIf { it.id == id }
        }
        val targetDate = existingForDate?.date ?: form.editingReportDate ?: form.selectedCreateDate ?: nowTs
        val daysAgo = calendarDaysBetween(targetDate, nowTs)
        val isRevisingRejected = existingForDate?.reviewStatus == ReportReviewStatus.REJECTED

        val error = when {
            outlet == null -> "Outlet penugasan belum ditemukan."
            totalRev <= 0L && totalSold <= 0 -> "Isi minimal jumlah produk terjual atau pendapatan tunai/QRIS."
            daysAgo < 0 -> "Tanggal laporan tidak boleh di masa depan."
            !resolvedUpdateId.isNullOrBlank() && daysAgo > MAX_REPORT_EDIT_DAYS_BACK && !isRevisingRejected ->
                "Laporan lebih dari $MAX_REPORT_EDIT_DAYS_BACK hari terakhir tidak dapat diubah lagi."
            resolvedUpdateId.isNullOrBlank() && daysAgo > MAX_REPORT_CREATE_DAYS_BACK ->
                "Laporan susulan hanya dapat dibuat maksimal $MAX_REPORT_CREATE_DAYS_BACK hari ke belakang."
            else -> null
        }
        if (error != null) {
            state.update { it.copy(reportForm = form.copy(errorMessage = error, pendingDuplicateReport = null)) }
            effects.send(OutletUiEffect.ShowSnackbar(error))
            return
        }

        state.update {
            it.copy(reportForm = form.copy(isSaving = true, errorMessage = null, pendingDuplicateReport = null))
        }

        if (resolvedUpdateId.isNullOrBlank()) {
            val (dayStart, dayEnd) = calendarDayBounds(targetDate)
            val existingInMemory = state.value.recentReports.firstOrNull {
                it.outletId == outlet!!.id && isSameCalendarDay(it.date, targetDate)
            }
            val existingReport = existingInMemory
                ?: dailyReportRepository.getDailyReportByOutletAndDate(outlet!!.id, dayStart, dayEnd).getOrNull()

            if (existingReport != null) {
                state.update {
                    it.copy(
                        reportForm = it.reportForm.copy(
                            isSaving = false,
                            pendingDuplicateReport = existingReport
                        )
                    )
                }
                return
            }
        }

        val currentSenderId = resolveCurrentUser()?.id ?: authRepository.getCurrentUserUid() ?: "staff"
        val report = DailyReport(
            id = resolvedUpdateId.orEmpty(),
            outletId = outlet!!.id,
            date = targetDate,
            cashRevenue = cashRev,
            qrisRevenue = qrisRev,
            totalSold = totalSold,
            createdBy = existingForDate?.createdBy?.takeIf { it.isNotBlank() } ?: currentSenderId,
            reviewStatus = ReportReviewStatus.PENDING,
            reviewNote = null,
            reviewedBy = null,
            reviewedAt = null
        )
        val expenses = form.expenses.map {
            DailyReportExpense(category = it.category, amount = it.amount, note = it.note.ifBlank { null })
        }
        val damaged = form.damagedMaterials.map {
            DailyReportDamagedMaterial(materialId = it.materialId, quantity = it.quantity, note = it.note.ifBlank { null })
        }

        dailyReportRepository.createDailyReport(
            report = report,
            products = soldProducts,
            expenses = expenses,
            damagedMaterials = damaged,
            allowRejectedOverride = isRevisingRejected
        )
            .onSuccess { savedReportId ->
                if (isSameCalendarDay(report.date, Timestamp.now())) {
                    val dailyTarget = outlet.dailyTarget.coerceAtLeast(1L)
                    val targetPct = (totalRev.toFloat() / dailyTarget.toFloat()).coerceIn(0f, 1f)
                    outletRepository.updateOutletDailySummary(outlet.id, totalRev, totalSold, targetPct)
                }
                val outletName = assignedOutletDisplayName(outlet)
                val dmgSum = damaged.sumOf { it.quantity }
                val highOtherExp = expenses.firstOrNull {
                    it.category == ExpenseCategory.OTHER && it.amount >= 200_000L
                }
                val hasAnomaly = dmgSum >= 10 || highOtherExp != null
                if (hasAnomaly) {
                    val reasons = buildList {
                        if (dmgSum >= 10) add("bahan rusak tinggi ($dmgSum unit)")
                        if (highOtherExp != null) add("pengeluaran Lainnya ${formatRupiah(highOtherExp.amount)}")
                    }.joinToString(" • ")
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Laporan perlu ditinjau — $outletName",
                            description = "Laporan harian mencurigakan: $reasons.",
                            type = NotificationType.REPORT_ANOMALY,
                            recipientRole = Role.OWNER,
                            targetOutletId = outlet.id,
                            targetReportId = savedReportId
                        )
                    )
                } else if (isRevisingRejected) {
                    notificationRepository?.createNotification(
                        AppNotification(
                            title = "Revisi laporan dikirim — $outletName",
                            description = "Staf mengirim ulang perbaikan laporan yang sebelumnya ditolak (omzet ${formatRupiah(totalRev)}).",
                            type = NotificationType.REPORT_REVISION_SUBMITTED,
                            recipientRole = Role.OWNER,
                            targetOutletId = outlet.id,
                            targetReportId = savedReportId
                        )
                    )
                }
                val successMsg = when {
                    isRevisingRejected -> "Revisi laporan berhasil dikirim ulang untuk ditinjau Owner."
                    resolvedUpdateId.isNullOrBlank() -> "Laporan harian berhasil disimpan ke Firestore."
                    else -> "Laporan harian berhasil diperbarui."
                }
                state.update { it.copy(reportForm = DailyReportFormState()) }
                effects.send(OutletUiEffect.ShowSnackbar(successMsg))
                effects.send(OutletUiEffect.DailyReportSaved)
            }
            .onFailure { e ->
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
                val msg = "Gagal menyimpan laporan harian: $detail"
                state.update { it.copy(reportForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OutletUiEffect.ShowSnackbar(msg))
            }
    }
}
