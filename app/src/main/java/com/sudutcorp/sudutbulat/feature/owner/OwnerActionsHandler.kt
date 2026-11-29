package com.sudutcorp.sudutbulat.feature.owner

import com.google.firebase.Timestamp
import com.google.firebase.firestore.GeoPoint
import com.sudutcorp.sudutbulat.core.util.ProfileImageProcessor
import com.sudutcorp.sudutbulat.core.util.formatRawTimeToDisplay
import com.sudutcorp.sudutbulat.core.util.isValidRawTime
import com.sudutcorp.sudutbulat.core.util.orDefaultMedan
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.AppNotification
import com.sudutcorp.sudutbulat.data.model.NotificationType
import com.sudutcorp.sudutbulat.data.model.Outlet
import com.sudutcorp.sudutbulat.data.model.ReportReviewStatus
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.data.model.RoutinePresetItem
import com.sudutcorp.sudutbulat.data.model.User
import com.sudutcorp.sudutbulat.data.remote.CloudinaryMediaUploader
import com.sudutcorp.sudutbulat.data.repository.DailyReportRepository
import com.sudutcorp.sudutbulat.data.repository.NotificationRepository
import com.sudutcorp.sudutbulat.data.repository.OutletRepository
import com.sudutcorp.sudutbulat.data.repository.UserRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

private fun Throwable.readableMessage(): String =
    localizedMessage?.takeIf { it.isNotBlank() } ?: javaClass.simpleName

/**
 * Handles validation and verified Firestore/Auth write operations for Owner CRUD flows
 * (outlets and users/staff). Never fakes local success when backend writes fail.
 */
class OwnerActionsHandler(
    private val outletRepository: OutletRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val state: MutableStateFlow<OwnerUiState>,
    private val effects: Channel<OwnerUiEffect>,
    private val dailyReportRepository: DailyReportRepository? = null,
    private val notificationRepository: NotificationRepository? = null,
    private val mediaUploader: CloudinaryMediaUploader = CloudinaryMediaUploader()
) {
    private fun outletDisplayName(outletId: String?): String {
        if (outletId.isNullOrBlank()) return "Belum ditugaskan"
        val outlet = state.value.outlets.firstOrNull { it.id == outletId }
        val raw = outlet?.name?.takeIf { it.isNotBlank() } ?: outletId
        return if (raw.startsWith("Outlet", ignoreCase = true)) raw else "Outlet $raw"
    }

    private suspend fun sendNotificationsSafely(notifications: List<AppNotification>) {
        if (notifications.isEmpty()) return
        notificationRepository?.createNotifications(notifications)
    }

    suspend fun toggleOutletOpenStatus(outletId: String) {
        val currentOutlet = state.value.outletItems.firstOrNull { it.id == outletId } ?: return
        val newOpen = !currentOutlet.isOpen

        outletRepository.setOutletOpen(outletId, newOpen)
            .onSuccess {
                state.update { current ->
                    val updated = current.outlets.map {
                        if (it.id == outletId) it.copy(isOpen = newOpen) else it
                    }
                    computeOwnerDerivedState(current.copy(outlets = updated))
                }
                val label = if (newOpen) "Buka" else "Tutup"
                sendNotificationsSafely(
                    listOf(
                        AppNotification(
                            title = "Status outlet diubah Owner",
                            description = "Owner mengubah status operasional ${currentOutlet.displayName} menjadi $label.",
                            type = NotificationType.OUTLET_STATUS_CHANGED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = outletId,
                            targetOutletId = outletId
                        )
                    )
                )
                effects.send(OwnerUiEffect.ShowSnackbar("Status ${currentOutlet.displayName} diubah ke $label."))
            }
            .onFailure { e ->
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal mengubah status outlet: ${e.readableMessage()}"))
            }
    }

    suspend fun saveOutletRoutinePreset(outletId: String, items: List<RoutinePresetItem>) {
        outletRepository.updateRoutinePreset(outletId, items)
            .onSuccess {
                state.update { current ->
                    val updated = current.outlets.map {
                        if (it.id == outletId) it.copy(routinePreset = items) else it
                    }
                    computeOwnerDerivedState(current.copy(outlets = updated))
                }
                val displayName = outletDisplayName(outletId)
                sendNotificationsSafely(
                    listOf(
                        AppNotification(
                            title = "Preset rutin diperbarui — $displayName",
                            description = "Owner memperbarui daftar preset distribusi rutin pagi untuk $displayName (${items.size} bahan).",
                            type = NotificationType.OUTLET_STATUS_CHANGED,
                            recipientRole = Role.WAREHOUSE,
                            targetOutletId = outletId
                        ),
                        AppNotification(
                            title = "Preset rutin outlet diperbarui",
                            description = "Owner memperbarui preset distribusi rutin pagi untuk $displayName (${items.size} bahan).",
                            type = NotificationType.OUTLET_STATUS_CHANGED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = outletId,
                            targetOutletId = outletId
                        )
                    )
                )
                effects.send(OwnerUiEffect.ShowSnackbar("Preset distribusi rutin outlet berhasil disimpan."))
            }
            .onFailure { e ->
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal menyimpan preset rutin: ${e.readableMessage()}"))
            }
    }

    suspend fun updateOutletPhoto(outletId: String, jpegBytes: ByteArray) {
        if (outletId.isBlank() || jpegBytes.isEmpty()) return
        state.update { it.copy(isUpdatingOutletPhoto = true) }

        val uploadResult = mediaUploader.uploadOutletPhoto(outletId = outletId, jpegBytes = jpegBytes)
        if (uploadResult.isFailure) {
            state.update { it.copy(isUpdatingOutletPhoto = false) }
            effects.send(
                OwnerUiEffect.ShowSnackbar(
                    "Gagal mengunggah foto outlet: ${uploadResult.exceptionOrNull()?.readableMessage()}"
                )
            )
            return
        }

        val uploadedUrl = uploadResult.getOrThrow()
        ProfileImageProcessor.cacheJpegForUrl(uploadedUrl, jpegBytes)

        outletRepository.updateOutletPhoto(outletId, uploadedUrl)
            .onSuccess {
                state.update { current ->
                    val updated = current.outlets.map {
                        if (it.id == outletId) it.copy(photoUrl = uploadedUrl) else it
                    }
                    computeOwnerDerivedState(current.copy(outlets = updated, isUpdatingOutletPhoto = false))
                }
                effects.send(OwnerUiEffect.ShowSnackbar("Foto profil ${outletDisplayName(outletId)} berhasil diperbarui."))
            }
            .onFailure { e ->
                state.update { it.copy(isUpdatingOutletPhoto = false) }
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal menyimpan foto outlet: ${e.readableMessage()}"))
            }
    }

    suspend fun removeOutletPhoto(outletId: String) {
        if (outletId.isBlank()) return
        state.update { it.copy(isUpdatingOutletPhoto = true) }

        outletRepository.updateOutletPhoto(outletId, null)
            .onSuccess {
                state.update { current ->
                    val updated = current.outlets.map {
                        if (it.id == outletId) it.copy(photoUrl = null) else it
                    }
                    computeOwnerDerivedState(current.copy(outlets = updated, isUpdatingOutletPhoto = false))
                }
                effects.send(OwnerUiEffect.ShowSnackbar("Foto profil ${outletDisplayName(outletId)} dihapus."))
            }
            .onFailure { e ->
                state.update { it.copy(isUpdatingOutletPhoto = false) }
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal menghapus foto outlet: ${e.readableMessage()}"))
            }
    }

    suspend fun assignStaffToOutlet(outletId: String, selectedStaffIds: Set<String>) {
        val baseUsers = state.value.users
        val previouslyAssigned = baseUsers
            .filter { it.role == Role.OUTLET && it.outletId == outletId }
            .map { it.id }
            .toSet()

        val newlyAdded = selectedStaffIds - previouslyAssigned
        val removed = previouslyAssigned - selectedStaffIds
        val oldOutletByUserId = baseUsers.associate { it.id to it.outletId }
        val targetOutletName = outletDisplayName(outletId)

        userRepository.updateOutletStaffAssignments(
            outletId = outletId,
            addUserIds = newlyAdded.toList(),
            removeUserIds = removed.toList()
        ).onSuccess {
            state.update { current ->
                val updatedUsers = current.users.map { user ->
                    when (user.id) {
                        in newlyAdded -> user.copy(outletId = outletId)
                        in removed -> user.copy(outletId = null)
                        else -> user
                    }
                }
                computeOwnerDerivedState(current.copy(users = updatedUsers))
            }
            val notifs = buildList {
                newlyAdded.forEach { uid ->
                    val oldId = oldOutletByUserId[uid]
                    val desc = if (!oldId.isNullOrBlank() && oldId != outletId) {
                        "Owner memindahkan penugasan outlet Anda: ${outletDisplayName(oldId)} → $targetOutletName."
                    } else {
                        "Owner menugaskan Anda untuk bekerja di $targetOutletName."
                    }
                    add(
                        AppNotification(
                            title = "Perubahan penugasan outlet",
                            description = desc,
                            type = NotificationType.STAFF_OUTLET_CHANGED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = outletId,
                            recipientUserId = uid,
                            targetOutletId = outletId
                        )
                    )
                }
                removed.forEach { uid ->
                    add(
                        AppNotification(
                            title = "Penugasan outlet dilepas",
                            description = "Owner melepas penugasan Anda dari $targetOutletName. Hubungi Owner untuk jadwal berikutnya.",
                            type = NotificationType.STAFF_OUTLET_CHANGED,
                            recipientRole = Role.OUTLET,
                            recipientUserId = uid,
                            targetOutletId = outletId
                        )
                    )
                }
            }
            sendNotificationsSafely(notifs)
            effects.send(OwnerUiEffect.ShowSnackbar("Penugasan staf berhasil disimpan."))
        }.onFailure { e ->
            effects.send(OwnerUiEffect.ShowSnackbar("Gagal menyimpan penugasan staf: ${e.readableMessage()}"))
        }
    }

    suspend fun reassignSingleStaffOutlet(userId: String, outletId: String?) {
        val currentUser = state.value.users.firstOrNull { it.id == userId }
        val oldOutletId = currentUser?.outletId
        userRepository.setUserOutlet(userId, outletId)
            .onSuccess {
                state.update { current ->
                    val updated = current.users.map {
                        if (it.id == userId) it.copy(outletId = outletId) else it
                    }
                    computeOwnerDerivedState(current.copy(users = updated))
                }
                if (oldOutletId != outletId) {
                    val newName = outletDisplayName(outletId)
                    val desc = when {
                        outletId.isNullOrBlank() ->
                            "Owner melepas penugasan Anda dari ${outletDisplayName(oldOutletId)}."
                        !oldOutletId.isNullOrBlank() ->
                            "Owner memindahkan penugasan outlet Anda: ${outletDisplayName(oldOutletId)} → $newName."
                        else ->
                            "Owner menugaskan Anda untuk bekerja di $newName."
                    }
                    sendNotificationsSafely(
                        listOf(
                            AppNotification(
                                title = "Perubahan penugasan outlet",
                                description = desc,
                                type = NotificationType.STAFF_OUTLET_CHANGED,
                                recipientRole = Role.OUTLET,
                                recipientOutletId = outletId,
                                recipientUserId = userId,
                                targetOutletId = outletId
                            )
                        )
                    )
                }
                effects.send(OwnerUiEffect.ShowSnackbar("Outlet penugasan staf berhasil diperbarui."))
            }
            .onFailure { e ->
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal memperbarui outlet staf: ${e.readableMessage()}"))
            }
    }

    suspend fun toggleUserActive(userId: String) {
        val target = state.value.users.firstOrNull { it.id == userId } ?: return
        val newActive = !target.isActive

        userRepository.setUserActive(userId, newActive)
            .onSuccess {
                state.update { current ->
                    val updated = current.users.map {
                        if (it.id == userId) it.copy(isActive = newActive) else it
                    }
                    computeOwnerDerivedState(current.copy(users = updated))
                }
                val statusText = if (newActive) "diaktifkan" else "dinonaktifkan"
                effects.send(OwnerUiEffect.ShowSnackbar("Akun ${target.name} berhasil $statusText."))
            }
            .onFailure { e ->
                effects.send(OwnerUiEffect.ShowSnackbar("Gagal mengubah status akun: ${e.readableMessage()}"))
            }
    }

    suspend fun submitNewOutlet() {
        val form = state.value.addOutletForm
        val cleanName = form.name.trim()
        val cleanAddress = form.address.trim()
        val error = when {
            cleanName.isBlank() -> "Nama outlet wajib diisi."
            cleanAddress.isBlank() -> "Alamat lengkap wajib diisi."
            !isValidRawTime(form.openTime) -> "Jam buka harus 4 digit valid (00.00–23.59)."
            !isValidRawTime(form.closeTime) -> "Jam tutup harus 4 digit valid (00.00–23.59)."
            else -> null
        }
        if (error != null) {
            state.update { it.copy(addOutletForm = form.copy(errorMessage = error)) }
            return
        }

        state.update { it.copy(addOutletForm = form.copy(isSaving = true, errorMessage = null)) }

        val normalizedName = cleanName.removePrefix("Outlet ").trim().ifBlank { cleanName }
        val resolvedCoord = GeoPoint(form.latitude, form.longitude).orDefaultMedan()
        val editingId = form.editingOutletId
        val slug = cleanName.removePrefix("Outlet ").removePrefix("outlet ")
            .lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')
            .ifBlank { "baru_${System.currentTimeMillis()}" }
        val targetOutletId = editingId ?: "outlet_$slug"

        val finalPhotoUrl: String? = when {
            form.pendingPhotoBytes != null -> {
                val uploadResult = mediaUploader.uploadOutletPhoto(
                    outletId = targetOutletId,
                    jpegBytes = form.pendingPhotoBytes
                )
                if (uploadResult.isFailure) {
                    val msg = "Gagal mengunggah foto outlet: ${uploadResult.exceptionOrNull()?.readableMessage()}"
                    state.update { it.copy(addOutletForm = form.copy(isSaving = false, errorMessage = msg)) }
                    effects.send(OwnerUiEffect.ShowSnackbar(msg))
                    return
                }
                val uploadedUrl = uploadResult.getOrThrow()
                ProfileImageProcessor.cacheJpegForUrl(uploadedUrl, form.pendingPhotoBytes)
                uploadedUrl
            }
            form.removeExistingPhoto -> null
            else -> form.existingPhotoUrl
        }

        if (editingId != null) {
            val existing = state.value.outlets.firstOrNull { it.id == editingId }
            if (existing == null) {
                val msg = "Data outlet tidak ditemukan untuk diperbarui."
                state.update { it.copy(addOutletForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OwnerUiEffect.ShowSnackbar(msg))
                return
            }

            val updatedOutlet = existing.copy(
                name = normalizedName,
                address = cleanAddress,
                coordinate = resolvedCoord,
                isActive = form.isActive,
                openTime = formatRawTimeToDisplay(form.openTime, existing.openTime.ifBlank { "08.00" }),
                closeTime = formatRawTimeToDisplay(form.closeTime, existing.closeTime.ifBlank { "21.00" }),
                dailyTarget = form.dailyTargetInput.toLongOrNull()?.takeIf { it > 0L } ?: existing.dailyTarget,
                photoUrl = finalPhotoUrl
            )

            val updateResult = outletRepository.updateOutlet(updatedOutlet)
            if (updateResult.isFailure) {
                val msg = "Gagal memperbarui outlet ke Firestore: ${updateResult.exceptionOrNull()?.readableMessage()}"
                state.update { it.copy(addOutletForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OwnerUiEffect.ShowSnackbar(msg))
                return
            }

            state.update { current ->
                val updatedOutlets = current.outlets.map { if (it.id == updatedOutlet.id) updatedOutlet else it }
                computeOwnerDerivedState(
                    current.copy(outlets = updatedOutlets, addOutletForm = AddOutletFormState())
                )
            }

            effects.send(OwnerUiEffect.ShowSnackbar("Detail Outlet ${updatedOutlet.name} berhasil diperbarui."))
            effects.send(OwnerUiEffect.NavigateBack)
            return
        }

        val newOutlet = Outlet(
            id = targetOutletId,
            name = normalizedName,
            address = cleanAddress,
            coordinate = resolvedCoord,
            isActive = true,
            isOpen = true,
            openTime = formatRawTimeToDisplay(form.openTime, "08.00"),
            closeTime = formatRawTimeToDisplay(form.closeTime, "21.00"),
            dailyTarget = form.dailyTargetInput.toLongOrNull() ?: 2_000_000L,
            photoUrl = finalPhotoUrl
        )

        val saveResult = outletRepository.saveOutlet(newOutlet)
        if (saveResult.isFailure) {
            val msg = "Gagal menyimpan outlet ke Firestore: ${saveResult.exceptionOrNull()?.readableMessage()}"
            state.update { it.copy(addOutletForm = form.copy(isSaving = false, errorMessage = msg)) }
            effects.send(OwnerUiEffect.ShowSnackbar(msg))
            return
        }

        val savedId = saveResult.getOrNull().orEmpty().ifBlank { newOutlet.id }
        val persistedOutlet = newOutlet.copy(id = savedId)

        if (form.selectedStaffIds.isNotEmpty()) {
            val assignResult = userRepository.assignUsersToOutlet(form.selectedStaffIds.toList(), savedId)
            if (assignResult.isFailure) {
                val msg = "Outlet tersimpan, tetapi penugasan staf gagal: ${assignResult.exceptionOrNull()?.readableMessage()}"
                state.update { it.copy(addOutletForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OwnerUiEffect.ShowSnackbar(msg))
                return
            }
        }

        state.update { current ->
            val updatedOutlets = current.outlets.filterNot { it.id == persistedOutlet.id } + persistedOutlet
            val updatedUsers = current.users.map { u ->
                if (u.id in form.selectedStaffIds) u.copy(outletId = persistedOutlet.id) else u
            }
            computeOwnerDerivedState(
                current.copy(outlets = updatedOutlets, users = updatedUsers, addOutletForm = AddOutletFormState())
            )
        }

        effects.send(OwnerUiEffect.ShowSnackbar("Outlet ${persistedOutlet.name} berhasil disimpan."))
        effects.send(OwnerUiEffect.NavigateBack)
    }

    suspend fun submitNewUser() {
        val form = state.value.addUserForm
        val cleanName = form.fullName.trim()
        val cleanEmail = form.email.trim().lowercase(Locale.ROOT)
        val prefix = if (form.selectedRole == Role.WAREHOUSE) "gudang" else "staff"
        val fallbackSlug = cleanName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24)
        val resolvedLoginCode = form.loginCode
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_]"), "")
            .ifBlank { if (fallbackSlug.isNotBlank()) "${prefix}_$fallbackSlug" else "" }

        val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        val loginCodeRegex = Regex("^[a-z0-9_]{3,32}$")
        val existingUsers = state.value.users

        val error = when {
            cleanName.isBlank() -> "Nama lengkap wajib diisi."
            !loginCodeRegex.matches(resolvedLoginCode) -> "Kode login minimal 3 karakter (huruf kecil, angka, atau _)."
            existingUsers.any { it.id.equals(resolvedLoginCode, ignoreCase = true) } ->
                "Kode login \"$resolvedLoginCode\" sudah digunakan akun lain."
            cleanEmail.isBlank() -> "Email akun wajib diisi."
            !emailRegex.matches(cleanEmail) -> "Format email tidak valid (contoh: dimas@gmail.com)."
            existingUsers.any { it.email.equals(cleanEmail, ignoreCase = true) } ->
                "Email $cleanEmail sudah terdaftar pada akun lain."
            form.password.length < 6 -> "Kata sandi sementara minimal 6 karakter."
            form.confirmPassword != form.password -> "Konfirmasi kata sandi tidak cocok."
            form.selectedRole == Role.OUTLET && form.selectedOutletId.isBlank() -> "Pilih outlet tempat staf ditugaskan."
            else -> null
        }
        if (error != null) {
            state.update { it.copy(addUserForm = form.copy(errorMessage = error)) }
            return
        }

        state.update { it.copy(addUserForm = form.copy(isSaving = true, errorMessage = null)) }

        // Upload optional profile photo before creating Firebase Auth account to avoid orphan auth users on upload failure
        val uploadedPhotoUrl: String? = if (form.pendingPhotoBytes != null && form.pendingPhotoBytes.isNotEmpty()) {
            val uploadResult = mediaUploader.uploadProfilePhoto(
                userId = resolvedLoginCode,
                jpegBytes = form.pendingPhotoBytes,
                folder = CloudinaryMediaUploader.DEFAULT_PROFILE_PHOTO_FOLDER
            )
            if (uploadResult.isFailure) {
                val msg = "Gagal mengunggah foto profil: ${uploadResult.exceptionOrNull()?.readableMessage()}"
                state.update { it.copy(addUserForm = form.copy(isSaving = false, errorMessage = msg)) }
                effects.send(OwnerUiEffect.ShowSnackbar(msg))
                return
            }
            val url = uploadResult.getOrThrow()
            ProfileImageProcessor.cacheJpegForUrl(url, form.pendingPhotoBytes)
            url
        } else {
            null
        }

        val authResult = authRepository.registerUserAccount(cleanEmail, form.password)
        if (authResult.isFailure) {
            val msg = "Gagal membuat akun Auth: ${authResult.exceptionOrNull()?.readableMessage()}"
            state.update { it.copy(addUserForm = form.copy(isSaving = false, errorMessage = msg)) }
            effects.send(OwnerUiEffect.ShowSnackbar(msg))
            return
        }

        val authUid = authResult.getOrNull()
        val newUser = User(
            id = resolvedLoginCode,
            name = cleanName,
            email = cleanEmail,
            role = form.selectedRole,
            outletId = if (form.selectedRole == Role.OUTLET) form.selectedOutletId else null,
            isActive = true,
            authUid = authUid,
            photoUrl = uploadedPhotoUrl
        )

        val saveResult = userRepository.saveUser(newUser)
        if (saveResult.isFailure) {
            val msg = "Akun Auth dibuat, tetapi gagal simpan profil ke Firestore: ${saveResult.exceptionOrNull()?.readableMessage()}"
            state.update { it.copy(addUserForm = form.copy(isSaving = false, errorMessage = msg)) }
            effects.send(OwnerUiEffect.ShowSnackbar(msg))
            return
        }

        state.update { current ->
            val updated = current.users.filterNot { it.id == newUser.id } + newUser
            computeOwnerDerivedState(
                current.copy(
                    users = updated,
                    addUserForm = AddUserFormState(
                        selectedOutletId = current.outletItems.firstOrNull { it.isActive }?.id.orEmpty()
                    )
                )
            )
        }

        effects.send(OwnerUiEffect.ShowSnackbar("Akun ${newUser.name} berhasil dibuat (kode: ${newUser.id})."))
        effects.send(OwnerUiEffect.NavigateBack)
    }

    private fun resolveReviewerId(): String {
        val currentEmail = authRepository.getCurrentUserEmail()
        val matched = state.value.users.firstOrNull {
            (!currentEmail.isNullOrBlank() && it.email.equals(currentEmail, ignoreCase = true)) || it.role == Role.OWNER
        }
        return matched?.id ?: "owner"
    }

    suspend fun approveDailyReport(reportId: String, note: String? = null) {
        val repo = dailyReportRepository ?: return
        if (reportId.isBlank()) return
        val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }
        val reviewerId = resolveReviewerId()
        val nowTs = Timestamp.now()

        state.update { it.copy(isReviewActionLoading = true) }
        repo.updateDailyReportReview(
            reportId = reportId,
            status = ReportReviewStatus.APPROVED,
            reviewedBy = reviewerId,
            reviewNote = cleanNote,
            reviewedAt = nowTs
        ).onSuccess {
            state.update { current ->
                val updatedReports = current.reports.map { rep ->
                    if (rep.id == reportId) {
                        rep.copy(
                            reviewStatus = ReportReviewStatus.APPROVED,
                            reviewNote = cleanNote,
                            reviewedBy = reviewerId,
                            reviewedAt = nowTs
                        )
                    } else {
                        rep
                    }
                }
                computeOwnerDerivedState(
                    current.copy(reports = updatedReports, isReviewActionLoading = false)
                )
            }
            val targetReport = state.value.reportListItems.firstOrNull { it.id == reportId }
            if (targetReport != null) {
                sendNotificationsSafely(
                    listOf(
                        AppNotification(
                            title = "Laporan harian disetujui Owner",
                            description = "Laporan ${targetReport.dateLabel} untuk ${targetReport.outletName} telah disetujui Owner.",
                            type = NotificationType.REPORT_APPROVED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = targetReport.outletId,
                            targetOutletId = targetReport.outletId,
                            targetReportId = reportId
                        )
                    )
                )
            }
            effects.send(OwnerUiEffect.ShowSnackbar("Laporan harian berhasil disetujui."))
        }.onFailure { e ->
            state.update { it.copy(isReviewActionLoading = false) }
            effects.send(OwnerUiEffect.ShowSnackbar("Gagal menyetujui laporan: ${e.readableMessage()}"))
        }
    }

    suspend fun rejectDailyReport(reportId: String, reason: String) {
        val repo = dailyReportRepository ?: return
        if (reportId.isBlank()) return
        val cleanReason = reason.trim()
        if (cleanReason.isBlank()) {
            effects.send(OwnerUiEffect.ShowSnackbar("Alasan penolakan laporan wajib diisi."))
            return
        }
        val reviewerId = resolveReviewerId()
        val nowTs = Timestamp.now()

        state.update { it.copy(isReviewActionLoading = true) }
        repo.updateDailyReportReview(
            reportId = reportId,
            status = ReportReviewStatus.REJECTED,
            reviewedBy = reviewerId,
            reviewNote = cleanReason,
            reviewedAt = nowTs
        ).onSuccess {
            state.update { current ->
                val updatedReports = current.reports.map { rep ->
                    if (rep.id == reportId) {
                        rep.copy(
                            reviewStatus = ReportReviewStatus.REJECTED,
                            reviewNote = cleanReason,
                            reviewedBy = reviewerId,
                            reviewedAt = nowTs
                        )
                    } else {
                        rep
                    }
                }
                computeOwnerDerivedState(
                    current.copy(reports = updatedReports, isReviewActionLoading = false)
                )
            }
            val targetReport = state.value.reportListItems.firstOrNull { it.id == reportId }
            if (targetReport != null) {
                sendNotificationsSafely(
                    listOf(
                        AppNotification(
                            title = "Laporan harian ditolak Owner",
                            description = "Laporan ${targetReport.dateLabel} perlu diperbaiki. Alasan: $cleanReason",
                            type = NotificationType.REPORT_REJECTED,
                            recipientRole = Role.OUTLET,
                            recipientOutletId = targetReport.outletId,
                            targetOutletId = targetReport.outletId,
                            targetReportId = reportId
                        )
                    )
                )
            }
            effects.send(
                OwnerUiEffect.ShowSnackbar("Laporan ditolak. Notifikasi perbaikan telah dikirim ke staf outlet.")
            )
        }.onFailure { e ->
            state.update { it.copy(isReviewActionLoading = false) }
            effects.send(OwnerUiEffect.ShowSnackbar("Gagal menolak laporan: ${e.readableMessage()}"))
        }
    }
}
